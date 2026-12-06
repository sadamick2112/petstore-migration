#!/usr/bin/env python3
"""Build the functional-equivalence matrix from requirements.md and real JUnit results.

The table is generated from test reports, not written by hand or by the AI, so every
"Pass" in the executive summary is backed by a test that actually ran.

Inputs (all relative to --root)
  docs/requirements.md        FR rows: | FR-03 | Behavior | Legacy evidence | Verification level |
                              Level: Contract (parity) | Contract (deviation: ADR-nnnn) | Design review |
                              Not verified. NFR rows are never read (ADR-0022 addendum).
  docs/design-spec.md         The "FR → slice map" table of §13 (FR ranges such as FR-01–12 are expanded,
                              bracketed test parts are dropped, "E2E journeys" is ignored).
  app/pom.xml                 The contract.pending property: slices whose contract tests are excluded.
  app/target/surefire-reports/*.xml and app/target/failsafe-reports/*.xml
                              JUnit XML reports. Surefire and Failsafe write display names into them
                              (usePhrasedTestCaseMethodName). A contract test's display name starts with
                              [FR-nn], then for a deviation its row's [ADR-nnnn], then optionally [ADR-0004]
                              for a REST test (design-spec §13).

Rules
  - Parity row: every test's ADR prefix is empty or exactly [ADR-0004].
  - Deviation row: every test's ADR prefix is [row ADR] or [row ADR][ADR-0004].
    A test that breaks the rule makes the row "Fail (ADR prefix)".
  - Only contract tests count: test cases whose classname starts with com.example.petstore.contract. A unit test
    with an FR display name is not evidence.
  - A contract test whose FR ID is not a row of requirements.md (e.g. a typo) fails the report ("Unknown FR IDs").
  - An FR whose mapped slices are all in contract.pending is "Pending" (not a gap). An FR with only some of its
    slices pending is judged on the tests that ran, with a note naming the pending slices.

Output
  docs/equivalence-matrix.md  (path can be changed with --out)

Usage
  python3 scripts/equivalence_matrix.py [--root .] [--out docs/equivalence-matrix.md] [--generated-at TEXT]
  The "Generated" timestamp is --generated-at, else SOURCE_DATE_EPOCH (UTC), else the current time.
  Exit code 1 if any Contract FR that is not Pending lacks a passing result, or a contract test names an unknown FR.
  Tests: .venv/bin/python3 -m unittest discover -s scripts -v (the image tests need Pillow; README)
"""
import argparse
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict
from datetime import datetime, timezone

FR_ID_RE = re.compile(r"FR-\d+")
NAME_PREFIX_RE = re.compile(r"^\[(FR-\d+)\]((?:\[ADR-\d{4}\])*)")
ADR_RE = re.compile(r"ADR-\d{4}")
DEVIATION_RE = re.compile(r"^Contract \(deviation: (ADR-\d{4})\)$", re.IGNORECASE)
RANGE_RE = re.compile(r"FR-(\d+)\s*[–-]\s*(\d+)")
SLICE_MAP_HEADING = "### FR → slice map"
REST_ADR = "ADR-0004"
POM_NS = {"m": "http://maven.apache.org/POM/4.0.0"}
CONTRACT_PACKAGE = "com.example.petstore.contract."


def read_requirements(path):
    """Returns FR rows only; NFR and other tables are skipped."""
    reqs = []
    with open(path, encoding="utf-8") as f:
        for line in f:
            cells = [c.strip() for c in line.strip().strip("|").split("|")]
            if cells and re.fullmatch(r"FR-\d+", cells[0]):
                cells += [""] * (4 - len(cells))
                level = cells[3] or "Contract"
                deviation = DEVIATION_RE.match(level)
                reqs.append({
                    "id": cells[0],
                    "behavior": cells[1],
                    "evidence": cells[2],
                    "level": level,
                    "contract": level.lower().startswith("contract"),
                    "adr": deviation.group(1) if deviation else None,
                })
    return reqs


def parse_name(name):
    """Returns (FR ID, [ADR IDs]) from a display name's leading prefix, or None."""
    m = NAME_PREFIX_RE.match(name)
    if not m:
        return None
    return m.group(1), ADR_RE.findall(m.group(2))


def adr_prefix_ok(row_adr, adrs):
    """row_adr is None for a parity row."""
    if row_adr is None:
        return adrs in ([], [REST_ADR])
    if row_adr == REST_ADR:
        return adrs == [REST_ADR]
    return adrs in ([row_adr], [row_adr, REST_ADR])


def read_results(root):
    results = defaultdict(list)  # FR ID -> [(test name, status, [ADR IDs])]
    patterns = ["app/target/surefire-reports/*.xml", "app/target/failsafe-reports/*.xml"]
    for pattern in patterns:
        for path in sorted(glob.glob(os.path.join(root, pattern))):
            for case in ET.parse(path).getroot().iter("testcase"):
                name = case.get("name", "")
                parsed = parse_name(name)
                if parsed is None or not case.get("classname", "").startswith(CONTRACT_PACKAGE):
                    continue
                cls = case.get("classname", "").rsplit(".", 1)[-1]
                if case.find("failure") is not None or case.find("error") is not None:
                    status = "Fail"
                elif case.find("skipped") is not None:
                    status = "Skipped"
                else:
                    status = "Pass"
                fr, adrs = parsed
                results[fr].append((f"{cls}: {name}", status, adrs))
    return results


def _frs_in(cell):
    cell = re.sub(r"\[[^\]]*\]", "", cell)  # bracketed test parts
    frs = set()
    for start, end in RANGE_RE.findall(cell):
        frs.update(f"FR-{n:02d}" for n in range(int(start), int(end) + 1))
    cell = RANGE_RE.sub("", cell)
    frs.update(FR_ID_RE.findall(cell))
    return frs


def read_slice_map(path):
    """Returns {FR ID: {slice tags}} from the design-spec FR → slice map table."""
    slices = defaultdict(set)
    in_section = False
    with open(path, encoding="utf-8") as f:
        for line in f:
            if line.startswith("#"):
                in_section = line.startswith(SLICE_MAP_HEADING)
                continue
            if not in_section or not line.startswith("|"):
                continue
            cells = [c.strip() for c in line.strip().strip("|").split("|")]
            if len(cells) < 2:
                continue
            slice_tag = cells[0].strip("`")
            if not re.fullmatch(r"[a-z]+", slice_tag):
                continue
            for fr in _frs_in(cells[1]):
                slices[fr].add(slice_tag)
    return dict(slices)


def read_pending(pom_path):
    if not os.path.exists(pom_path):
        return set()
    root = ET.parse(pom_path).getroot()
    el = root.find("m:properties/m:contract.pending", POM_NS)
    if el is None:
        el = root.find("properties/contract.pending")
    text = (el.text or "") if el is not None else ""
    return {s.strip() for s in text.split(",") if s.strip()}


def outcome_for(req, tests, slices, pending):
    """Returns (outcome, note)."""
    if not req["contract"]:
        return "n/a (" + req["level"] + ")", ""
    mapped = slices.get(req["id"], set())
    pending_here = sorted(mapped & pending)
    if mapped and mapped <= pending:
        return "Pending", ""
    note = ("pending: " + ", ".join(pending_here)) if pending_here else ""
    if not tests:
        return "No test", note
    if not all(adr_prefix_ok(req["adr"], adrs) for _, _, adrs in tests):
        return "Fail (ADR prefix)", note
    statuses = {s for _, s, _ in tests}
    if statuses == {"Pass"}:
        return "Pass", note
    if "Fail" in statuses:
        return "Fail", note
    return "Skipped", note


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    ap.add_argument("--out", default="docs/equivalence-matrix.md")
    ap.add_argument("--generated-at", help="timestamp text to write instead of the current time")
    args = ap.parse_args()

    reqs = read_requirements(os.path.join(args.root, "docs/requirements.md"))
    if not reqs:
        sys.exit("No FR rows found in docs/requirements.md")
    results = read_results(args.root)
    slices = read_slice_map(os.path.join(args.root, "docs/design-spec.md"))
    pending = read_pending(os.path.join(args.root, "app/pom.xml"))

    known = {r["id"] for r in reqs}
    unknown = sorted(
        (fr, n) for fr, tests in results.items() if fr not in known for n, _, _ in tests
    )
    rows, gaps = [], []
    kind_total, kind_pass = defaultdict(int), defaultdict(int)
    pending_count = 0
    for r in reqs:
        tests = results.get(r["id"], [])
        outcome, note = outcome_for(r, tests, slices, pending)
        kind = "deviation" if r["adr"] else "parity"
        kind_cell = f"deviation ({r['adr']})" if r["adr"] else ("parity" if r["contract"] else "—")
        if r["contract"]:
            kind_total[kind] += 1
            if outcome == "Pass":
                kind_pass[kind] += 1
            elif outcome == "Pending":
                pending_count += 1
            else:
                gaps.append(r["id"])
        test_names = "<br>".join(f"{n} ({s})" for n, s, _ in tests) or "—"
        rows.append(
            f"| {r['id']} | {kind_cell} | {r['behavior']} | {r['evidence']} | {r['level']} | {test_names} "
            f"| **{outcome}** | {note or '—'} |"
        )

    summary = [
        f"Parity rows passing: {kind_pass['parity']} / {kind_total['parity']}",
        f"Deviation rows passing: {kind_pass['deviation']} / {kind_total['deviation']}",
        f"Pending: {pending_count}",
    ]
    if args.generated_at:
        now = args.generated_at
    elif os.environ.get("SOURCE_DATE_EPOCH"):
        stamp = datetime.fromtimestamp(int(os.environ["SOURCE_DATE_EPOCH"]), timezone.utc)
        now = stamp.strftime("%Y-%m-%d %H:%M UTC")
    else:
        now = datetime.now(timezone.utc).strftime("%Y-%m-%d %H:%M UTC")
    out = [
        "# Functional Equivalence Matrix",
        "",
        f"_Generated {now} by `scripts/equivalence_matrix.py` from JUnit reports. Do not edit by hand._",
        "",
        *[f"- **{line}**" for line in summary],
        f"- Pending slices (`contract.pending`): {', '.join(sorted(pending)) or 'none'}",
        f"- Total functional requirements: {len(reqs)}",
        "",
        "| FR | Kind | Behavior | Legacy evidence | Verification level | Tests | Result | Notes |",
        "|---|---|---|---|---|---|---|---|",
        *rows,
        "",
    ]
    if gaps:
        out += ["## Gaps", "", *[f"- {g}" for g in gaps], ""]
    if unknown:
        out += ["## Unknown FR IDs", "", *[f"- {fr}: {n}" for fr, n in unknown], ""]
    out_path = os.path.join(args.root, args.out)
    os.makedirs(os.path.dirname(out_path) or ".", exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        f.write("\n".join(out))
    print(f"Wrote {args.out}: {'; '.join(summary)}; gaps: {gaps or 'none'}"
          + (f"; unknown FR IDs: {sorted({fr for fr, _ in unknown})}" if unknown else ""))
    sys.exit(1 if gaps or unknown else 0)


if __name__ == "__main__":
    main()
