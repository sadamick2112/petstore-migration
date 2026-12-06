"""Summaries for T-EVIDENCE, read from repo files only. Usage: python3 docs/evidence/summarize.py <repo-root> <kind>
kind: areas (equivalence matrix by requirements.md section), audit (audit.md dispositions by section),
tests (JUnit XML counts), coverage (JaCoCo CSV totals)."""
import csv, glob, re, sys, xml.etree.ElementTree as ET
from collections import Counter, OrderedDict

root, kind = sys.argv[1], sys.argv[2]


def areas():
    sec, fr_sec = None, {}
    for line in open(f"{root}/docs/requirements.md", encoding="utf-8"):
        m = re.match(r"## (\d+)\. (.*)", line)
        if m:
            sec = m.group(2).strip()
        m = re.match(r"\| (FR-\d+) \|", line)
        if m:
            fr_sec[m.group(1)] = sec
    rows = OrderedDict()
    for line in open(f"{root}/docs/equivalence-matrix.md", encoding="utf-8"):
        if not line.startswith("| FR-"):
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        fr, kind_, level, result = cells[0], cells[1], cells[4], cells[6]
        r = rows.setdefault(fr_sec[fr], Counter())
        r["requirements"] += 1
        r["parity" if kind_.startswith("parity") else "deviation"] += 1
        r["contract"] += level.startswith("Contract")
        r["design review"] += level.startswith("Design review")
        r["not verified"] += level.startswith("Not verified")
        r["pass"] += result.strip("*").startswith("Pass")
    print("| Area (requirements.md section) | Requirements | Parity | Deviation | Contract-verified | Passing | Design review | Not verified |")
    print("|---|---|---|---|---|---|---|---|")
    tot = Counter()
    for a, r in rows.items():
        tot.update(r)
        print(f"| {a} | {r['requirements']} | {r['parity']} | {r['deviation']} | {r['contract']} | {r['pass']} | {r['design review']} | {r['not verified']} |")
    print(f"| **Total** | {tot['requirements']} | {tot['parity']} | {tot['deviation']} | {tot['contract']} | {tot['pass']} | {tot['design review']} | {tot['not verified']} |")


def audit():
    sec, rows = None, OrderedDict()
    for line in open(f"{root}/docs/discovery/audit.md", encoding="utf-8"):
        m = re.match(r"## (.*)", line)
        if m:
            sec = m.group(1).strip()
        if not line.startswith("| AUD-"):
            continue
        disp = line.strip().strip("|").split("|")[5].strip()
        labels = set(re.findall(r"\*\*(Fix in migration|Preserve|Follow-up)\*\*", disp))
        r = rows.setdefault(sec, Counter())
        r["findings"] += 1
        for lab in labels:
            r[lab] += 1
        r["mixed"] += len(labels) > 1
        r["unclassified"] += not labels
        r["deviation"] += "deviation)" in disp
    print("A finding whose disposition names several parts (e.g. Preserve X; Fix Y) counts once in each column it names.")
    print()
    print("| Area | Findings | Fix in migration | Deviation (user-visible fix) | Preserve | Follow-up | Mixed | Unclassified |")
    print("|---|---|---|---|---|---|---|---|")
    tot = Counter()
    for a, r in rows.items():
        tot.update(r)
        print(f"| {a} | {r['findings']} | {r['Fix in migration']} | {r['deviation']} | {r['Preserve']} | {r['Follow-up']} | {r['mixed']} | {r['unclassified']} |")
    print(f"| **Total** | {tot['findings']} | {tot['Fix in migration']} | {tot['deviation']} | {tot['Preserve']} | {tot['Follow-up']} | {tot['mixed']} | {tot['unclassified']} |")


def tests():
    for name in ("surefire-reports", "failsafe-reports"):
        c, contract = Counter(), Counter()
        for p in glob.glob(f"{root}/app/target/{name}/*.xml"):
            for t in ET.parse(p).getroot().iter("testcase"):
                s = "failed" if t.find("failure") is not None or t.find("error") is not None else (
                    "skipped" if t.find("skipped") is not None else "passed")
                c[s] += 1
                if (t.get("classname") or "").startswith("com.example.petstore.contract"):
                    contract[s] += 1
        print(f"{name}: {sum(c.values())} tests: {c['passed']} passed, {c['failed']} failed, {c['skipped']} skipped; "
              f"contract package: {sum(contract.values())} ({contract['passed']} passed, {contract['failed']} failed, {contract['skipped']} skipped)")


def coverage():
    t = Counter()
    for r in csv.DictReader(open(f"{root}/app/target/site/jacoco/jacoco.csv")):
        for k in ("LINE", "BRANCH"):
            t[k + "_M"] += int(r[k + "_MISSED"])
            t[k + "_C"] += int(r[k + "_COVERED"])
    for k in ("LINE", "BRANCH"):
        cov, tot = t[k + "_C"], t[k + "_C"] + t[k + "_M"]
        print(f"{k.lower()}: {cov} / {tot} covered = {100 * cov / tot:.1f}%")


{"areas": areas, "audit": audit, "tests": tests, "coverage": coverage}[kind]()
