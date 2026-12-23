---
name: rwg3-biome-audit
description: Report RWG3 biome families, variant terrain categories and tags, climate profiles, legacy RWG and BOP entries, and biome migration TODOs from the current checkout.
---

From the RWG3 checkout, run `./gradlew -q biomeAuditData`. The output contains tab-separated `profile` rows (label and registered families) and `biome` rows (relative ID, name, family, terrain category, tags, source name, source kind, baseline eligibility, and legacy placements). Optional BOP definitions are included even when the mod is absent. If the task fails, report the error and use source inspection for facts you can verify.

Produce a Markdown report with these sections:

1. Updated families. Group by registered family and give columns for family tags, plains, hills, and mountains. Derive shared tags by intersection, and show each variant's additional tags beside its name.
2. Climate profiles. List each profile and its families, showing Hot Desert fallback for empty profiles.
3. Legacy RWG variants. List entries outside the registered families with a Vanilla source, including legacy pools and placements.
4. Legacy BOP support. Use the same columns for remaining BOP entries.
5. Validation and TODOs. Flag any registered family and terrain category without a baseline-eligible variant. Search biome, decoration, terrain, and support sources for TODOs and link each finding to its path and line.

Keep the report read-only. Distinguish source-level coverage from validation performed in a running world.
