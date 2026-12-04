#!/usr/bin/env python3
"""Build the functional-equivalence matrix from requirements.md and real JUnit results.

The table is generated from test reports, not written by hand or by the AI, so every
"Pass" in the executive summary is backed by a test that actually ran.

Inputs
  docs/requirements.md        Functional requirements table. Rows look like:
                              | FR-03 | Add item to cart | legacy/.../ShoppingCartEJB.java | Contract |
                              Columns: ID | Behavior | Legacy evidence | Verification level
                              Verification level: Contract | Design review | Not verified
  app/target/surefire-reports/*.xml and app/target/failsafe-reports/*.xml
                              JUnit XML reports. Each contract test's display name or method
                              name must contain its FR ID, e.g. @DisplayName("[FR-03] adds item to cart").

Output
  docs/equivalence-matrix.md  (path can be changed with --out)

Usage
  python3 scripts/equivalence_matrix.py [--root .] [--out docs/equivalence-matrix.md]
  Exit code 1 if any FR marked "Contract" has no passing test, so CI can fail on gaps.
"""
import argparse
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict
from datetime import datetime, timezone

FR_RE = re.compile(r"\bFR-\d+\b")


def read_requirements(path):
    reqs = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            cells = [c.strip() for c in line.strip().strip("|").split("|")]
            if cells and re.fullmatch(r"FR-\d+", cells[0]):
                cells += [""] * (4 - len(cells))
                reqs.append({"id": cells[0], "behavior": cells[1],
                             "evidence": cells[2], "level": cells[3] or "Contract"})
    return reqs


def read_results(root):
    results = defaultdict(list)  # FR ID -> [(test name, status)]
    patterns = ["app/target/surefire-reports/*.xml", "app/target/failsafe-reports/*.xml"]
    for pattern in patterns:
        for path in glob.glob(os.path.join(root, pattern)):
            for case in ET.parse(path).getroot().iter("testcase"):
                name = case.get("name", "")
                cls = case.get("classname", "").rsplit(".", 1)[-1]
                if case.find("failure") is not None or case.find("error") is not None:
                    status = "Fail"
                elif case.find("skipped") is not None:
                    status = "Skipped"
                else:
                    status = "Pass"
                for fr in set(FR_RE.findall(name + " " + case.get("classname", ""))):
                    results[fr].append((f"{cls}: {name}", status))
    return results


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ap.add_argument("--out", default="docs/equivalence-matrix.md")
    args = ap.parse_args()

    reqs = read_requirements(os.path.join(args.root, "docs/requirements.md"))
    results = read_results(args.root)
    if not reqs:
        sys.exit("No FR rows found in docs/requirements.md")

    rows, gaps = [], []
    counts = defaultdict(int)
    for r in reqs:
        tests = results.get(r["id"], [])
        statuses = {s for _, s in tests}
        if r["level"].lower().startswith("contract"):
            if not tests:
                outcome = "No test"
            elif statuses == {"Pass"}:
                outcome = "Pass"
            elif "Fail" in statuses:
                outcome = "Fail"
            else:
                outcome = "Skipped"
            if outcome != "Pass":
                gaps.append(r["id"])
        else:
            outcome = "n/a (" + r["level"] + ")"
        counts[outcome] += 1
        test_names = "<br>".join(f"{n} ({s})" for n, s in tests) or "—"
        rows.append(f"| {r['id']} | {r['behavior']} | {r['evidence']} | {r['level']} | {test_names} | **{outcome}** |")

    contract = [r for r in reqs if r["level"].lower().startswith("contract")]
    passed = sum(1 for r in contract if r["id"] not in gaps)
    now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    out = [
        "# Functional Equivalence Matrix",
        "",
        f"_Generated {now} by `scripts/equivalence_matrix.py` from JUnit reports. Do not edit by hand._",
        "",
        f"**Contract-verified requirements passing: {passed} / {len(contract)}**  ",
        f"Total functional requirements: {len(reqs)}",
        "",
        "| FR | Behavior | Legacy evidence | Verification level | Tests | Result |",
        "|---|---|---|---|---|---|",
        *rows,
        "",
    ]
    if gaps:
        out += ["## Gaps", "", *[f"- {g}" for g in gaps], ""]
    os.makedirs(os.path.dirname(os.path.join(args.root, args.out)), exist_ok=True)
    with open(os.path.join(args.root, args.out), "w", encoding="utf-8") as f:
        f.write("\n".join(out))
    print(f"Wrote {args.out}: {passed}/{len(contract)} contract-verified FRs passing; gaps: {gaps or 'none'}")
    sys.exit(1 if gaps else 0)


if __name__ == "__main__":
    main()
