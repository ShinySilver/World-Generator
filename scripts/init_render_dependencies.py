"""Check out the pinned development renderer stack without replacing existing checkouts."""

from pathlib import Path
import subprocess
import tempfile


def git(*args):
    return subprocess.check_output(["git", *map(str, args)], text=True).strip()


def main():
    root = Path(__file__).resolve().parents[1]
    dependencies = root / "dependencies"
    dependencies.mkdir(exist_ok=True)
    for line in (root / "gradle/local-render-dependencies.lock").read_text().splitlines():
        name, repo, revision = line.split()
        target = dependencies / name
        if target.exists():
            actual = git("-C", target, "rev-parse", "HEAD")
            if actual != revision:
                raise SystemExit(f"{target} is at {actual}. Expected {revision}. The checkout was preserved.")
            continue
        with tempfile.TemporaryDirectory(dir=dependencies) as staging:
            checkout = Path(staging) / name
            git("clone", "--no-checkout", f"https://github.com/{repo}.git", checkout)
            git("-C", checkout, "checkout", "--detach", revision)
            checkout.rename(target)
        print(f"{name} {revision}")


if __name__ == "__main__":
    main()
