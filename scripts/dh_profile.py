#!/usr/bin/env python3
"""Turn a DH profiling run into a timeline, flamegraphs, and hotspot report."""
import argparse
from collections import Counter, defaultdict
import csv
from html import escape
import json
from pathlib import Path
import re
import subprocess


EVENT = re.compile(r"\[DH-PROFILE\] stage=([\w-]+) ns=(\d+) pos=(-?\d+) value=(-?\d+)")
KINDS = {
    "cpu": {"jdk.ExecutionSample": None, "jdk.NativeMethodSample": None, "profiler.CpuSample": None},
    "wall": {"profiler.WallClockSample": "samples"},
    "alloc": {"jdk.ObjectAllocationSample": "weight", "jdk.ObjectAllocationInNewTLAB": "tlabSize",
              "jdk.ObjectAllocationOutsideTLAB": "allocationSize"},
    "live": {"profiler.LiveObject": "allocationSize"},
}
PIPELINE = {
    "dispatch queue wait": ("queued", "generation-start"),
    "generation worker wait": ("generation-start", "preview-start"),
    "detached preview": ("preview-start", "preview-end"),
    "render-loader queue wait": ("loader-queued", "loader-start"),
    "column loading and conversion": ("loader-start", "geometry-start"),
    "geometry building": ("geometry-start", "geometry-end"),
    "vertex buffer preparation": ("geometry-end", "mesh-built"),
    "load through complete mesh": ("loader-start", "mesh-built"),
    "generation": ("generation-start", "generation-end"),
    "generation to write": ("generation-end", "database-write"),
    "mesh to upload": ("mesh-built", "gpu-uploaded"),
    "upload to first draw": ("gpu-uploaded", "first-draw"),
    "request to first draw": ("queued", "first-draw"),
}


def read_recording(recording):
    events = {name for kinds in KINDS.values() for name in kinds} | {"jdk.DirectBufferStatistics"}
    output = subprocess.check_output(["jfr", "print", "--json", "--stack-depth", "128",
                                      "--events", ",".join(sorted(events)), str(recording)])
    return json.loads(output)["recording"]["events"]


def stacks_for(events, kinds):
    stacks = Counter()
    for event in events:
        if event["type"] not in kinds:
            continue
        data = event["values"]
        field = kinds[event["type"]]
        thread = data.get("sampledThread") or data.get("eventThread") or {}
        frames = (data.get("stackTrace") or {}).get("frames") or []
        names = [frame["method"]["type"]["name"].replace("/", ".") + "." + frame["method"]["name"]
                 for frame in reversed(frames)]
        allocated = data.get("objectClass")
        if allocated:
            names.append(allocated["name"].replace("/", "."))
        if names:
            stacks[(thread.get("javaName") or thread.get("osName") or "unknown thread", *names)] += (
                data.get(field) or (1 if field is None else 0))
    return +stacks


def flamegraph(path, stacks, title):
    totals = Counter()
    children = defaultdict(set)
    for stack, weight in stacks.items():
        for depth in range(1, len(stack) + 1):
            prefix = stack[:depth]
            totals[prefix] += weight
            children[prefix[:-1]].add(prefix)

    width, row = 1200, 18
    height = (max(map(len, stacks), default=0) + 2) * row
    rects = []

    def render(prefix, left, span):
        if prefix:
            y = height - (len(prefix) + 1) * row
            tip = escape(" → ".join(prefix))
            color = sum(map(ord, prefix[-1])) % 150
            rects.append(f'<g><title>{tip} ({totals[prefix]:,})</title>'
                         f'<rect x="{left:.3f}" y="{y}" width="{span:.3f}" height="17" fill="hsl({color},70%,75%)"/>'
                         f'<text x="{left + 3:.3f}" y="{y + 13}">{escape(prefix[-1][:int(span / 7)]) if span >= 20 else ""}</text></g>')
        total = totals[prefix] if prefix else sum(stacks.values())
        for child in sorted(children[prefix]):
            size = span * totals[child] / total
            if size >= 0.2:
                render(child, left, size)
            left += size

    if stacks:
        render((), 0, width)
    title = escape(title)
    path.write_text(f'<!doctype html><meta charset="utf-8"><title>{title}</title><h1>{title}</h1>'
                    f'<svg width="{width}" height="{height}" style="font:12px monospace">'
                    + "".join(rects) + "</svg>")


def section_bounds(pos):
    def signed28(value):
        return ((value & ((1 << 28) - 1)) ^ (1 << 27)) - (1 << 27)

    detail = pos & 127
    return signed28(pos >> 8) << detail, signed28(pos >> 36) << detail, 1 << detail


def near_coverage(rows, start, x, z, radius):
    target = {(sx, sz) for sx in range((x - radius) // 64, (x + radius) // 64 + 1)
              for sz in range((z - radius) // 64, (z + radius) // 64 + 1)}
    seen = set()
    for ns, stage, pos, _ in rows:
        if stage != "first-draw":
            continue
        sx, sz, width = section_bounds(pos)
        seen.update((tx, tz) for tx, tz in target
                    if sx <= tx * 64 < sx + width and sz <= tz * 64 < sz + width)
        if seen == target:
            return f"All {len(target)} near-origin tiles had a draw submission after {(ns - start) / 1e6:,.1f} ms."
    return f"{len(seen)} of {len(target)} near-origin tiles had a draw submission by the end of the run."


def write_throughput(rows, output):
    if not any(stage.startswith("executor-") for _, stage, _, _ in rows):
        return []
    origin = min(ns for ns, stage, _, _ in rows if stage.startswith("executor-"))
    samples = defaultdict(lambda: defaultdict(list))
    for ns, stage, _, value in rows:
        if ns >= origin:
            samples[(ns - origin) // 1_000_000_000][stage].append(value)
    completions = ("preview-end", "database-write", "geometry-end", "mesh-built", "gpu-uploaded", "first-draw")
    metrics = [f"executor-{name}-{metric}" for name in ("generation", "loader", "file")
               for metric in ("queue", "running", "completed", "can-run", "budget")]
    with (output / "throughput.csv").open("w", newline="") as file:
        writer = csv.writer(file)
        writer.writerow(["second", *completions, "retrieval-waiting", *metrics])
        for second, stages in sorted(samples.items()):
            gauge = [round(sum(stages[key]) / len(stages[key]), 2) if stages[key] else ""
                     for key in ("retrieval-waiting", *metrics)]
            writer.writerow([second, *(len(stages[key]) for key in completions), *gauge])
    return ["[Per-second completions, queue depth, and active worker slots](throughput.csv)", ""]


def drawn_mesh_timings(sections):
    phases = ("first-draw", "gpu-uploaded", "mesh-built", "geometry-end", "geometry-start", "loader-start")
    spans = defaultdict(list)
    for stages in sections.values():
        if not stages["first-draw"]:
            continue
        times = [stages["first-draw"][0]]
        for phase in phases[1:]:
            preceding = next((ns for ns in reversed(stages[phase]) if ns <= times[-1]), None)
            if preceding is None:
                break
            times.append(preceding)
        if len(times) == len(phases):
            spans["Geometry building"].append((times[3] - times[4]) / 1e6)
            spans["Load through complete mesh"].append((times[2] - times[5]) / 1e6)
    if not spans:
        return []
    report = ["", "### Builds associated with a first draw", "",
              "Each first draw is paired with the latest preceding stages at the same section ID."]
    for name, durations in spans.items():
        durations.sort()
        report.append(f"- {name} median {durations[len(durations)//2]:,.1f} ms "
                      f"and p95 {durations[(len(durations)-1)*95//100]:,.1f} ms across {len(durations):,} sections.")
    return report


def timeline(log, output, origin, radius):
    rows = []
    for line in log.read_text(errors="replace").splitlines():
        match = EVENT.search(line)
        if match:
            stage, ns, pos, value = match.groups()
            rows.append((int(ns), stage, int(pos), int(value)))
    rows.sort()
    with (output / "timeline.csv").open("w", newline="") as file:
        writer = csv.writer(file)
        writer.writerow(["nano_time", "stage", "section", "value"])
        writer.writerows(rows)
    sections = defaultdict(lambda: defaultdict(list))
    gpu = []
    for ns, stage, pos, value in rows:
        if stage == "gpu-bytes":
            gpu.append(value)
        elif not stage.startswith("executor-") and stage != "retrieval-waiting":
            sections[pos][stage].append(ns)
    report = ["## DH lifecycle", "", f"{len(rows):,} events across {len(sections):,} section IDs.", ""]
    report.extend(write_throughput(rows, output))
    draws = [ns for ns, stage, _, _ in rows if stage == "first-draw"]
    if draws:
        report.append(f"First observed draw was {(draws[0] - rows[0][0]) / 1e6:,.1f} ms after the first event.")
    if origin and rows:
        report.append(near_coverage(rows, rows[0][0], *origin, radius))
    if gpu:
        report.append(f"Peak tracked GL buffer capacity was {max(gpu):,} bytes. Last observed capacity was {gpu[-1]:,} bytes.")
    for label, (start, end) in PIPELINE.items():
        durations = []
        for stages in sections.values():
            if stages[start]:
                first = stages[start][0]
                finish = next((ns for ns in stages[end] if ns >= first), None)
                if finish is not None:
                    durations.append((finish - first) / 1e6)
        if durations:
            durations.sort()
            report.append(f"- {label.capitalize()} median {durations[len(durations)//2]:,.1f} ms "
                          f"and p95 {durations[(len(durations)-1)*95//100]:,.1f} ms across {len(durations):,} sections.")
    return report + drawn_mesh_timings(sections)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--log", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--origin", nargs=2, type=int, metavar=("X", "Z"))
    parser.add_argument("--radius", type=int, default=128)
    parser.add_argument("recordings", type=Path, nargs="*")
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    report = ["# DH profiling results", "", "[Section lifecycle timeline](timeline.csv)", ""]
    report.extend(timeline(args.log, args.output, args.origin, args.radius))
    for recording in args.recordings:
        events = read_recording(recording)
        report.extend(["", f"## {recording.name}"])
        for name, kinds in KINDS.items():
            stacks = stacks_for(events, kinds)
            if not stacks:
                continue
            graph = f"{recording.stem}-{name}.html"
            flamegraph(args.output / graph, stacks, f"{recording.stem} {name}")
            leaf = Counter()
            dh = Counter()
            for stack, weight in stacks.items():
                leaf[stack[-1]] += weight
                if any(frame.startswith(("com.seibel.distanthorizons.", "com.irythill.rwg3.")) for frame in stack):
                    dh[stack[-1]] += weight
            total = sum(stacks.values())
            report.extend(["", f"[{name.upper()} flamegraph]({graph})", "",
                           f"{sum(dh.values()) / total:.1%} of recorded weight had DH or RWG3 in the stack."])
            if name == "cpu":
                workers = Counter()
                for stack, weight in stacks.items():
                    role = re.sub(r"\[\d+\]$", "", stack[0])
                    if role.startswith("DH-"):
                        workers[role] += weight
                if workers:
                    report.append("Top DH worker groups by recorded weight")
                    for role, weight in workers.most_common(5):
                        report.append(f"- {role} accounted for {weight / total:.1%} of total recorded weight.")
                    report.append("")
            for frame, weight in (dh or leaf).most_common(10):
                report.append(f"- `{frame}` accounted for {weight / total:.1%} of total recorded weight.")
        direct = [event["values"] for event in events if event["type"] == "jdk.DirectBufferStatistics"]
        if direct:
            report.append(f"Last direct-buffer snapshot: {direct[-1].get('memoryUsed', 'unknown')} bytes used.")
    if not args.recordings:
        report.extend(["", "No JFR input was supplied. This report contains lifecycle events only."])
    (args.output / "hotspots.md").write_text("\n".join(report) + "\n")


if __name__ == "__main__":
    main()
