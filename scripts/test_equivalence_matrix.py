"""Tests for equivalence_matrix.py (T-TOOLING). Run: .venv/bin/python3 -m unittest discover -s scripts -v (the image tests need Pillow; README)

Each case in scripts/testdata/<case>/ is a mini repository root: docs/requirements.md, docs/design-spec.md (the
FR -> slice map), app/pom.xml (contract.pending) and app/target/surefire-reports/*.xml.
"""

import os
import subprocess
import sys
import tempfile
import unittest

import equivalence_matrix as em

HERE = os.path.dirname(os.path.abspath(__file__))
SCRIPT = os.path.join(HERE, "equivalence_matrix.py")
TESTDATA = os.path.join(HERE, "testdata")


def run_case(case):
    """Runs the script on a fixture root; returns (exit code, {FR: row dict}, report text)."""
    with tempfile.TemporaryDirectory() as tmp:
        out = os.path.join(tmp, "matrix.md")
        proc = subprocess.run(
            [sys.executable, "-I", SCRIPT, "--root", os.path.join(TESTDATA, case), "--out", out],
            capture_output=True,
            text=True,
            check=False,
        )
        with open(out, encoding="utf-8") as f:
            text = f.read()
    header, rows = None, {}
    for line in text.splitlines():
        if not line.startswith("|"):
            continue
        cells = [c.strip() for c in line.strip().strip("|").split("|")]
        if cells[0] == "FR":
            header = cells
        elif header and cells[0].startswith("FR-"):
            rows[cells[0]] = dict(zip(header, cells))
    return proc.returncode, rows, text


def result(rows, fr):
    return rows[fr]["Result"].strip("*")


class PassCase(unittest.TestCase):
    def setUp(self):
        self.code, self.rows, self.text = run_case("pass")

    def test_every_contract_row_passes_and_exit_is_zero(self):
        self.assertEqual(0, self.code, self.text)
        for fr in ("FR-01", "FR-02", "FR-03", "FR-04"):
            self.assertEqual("Pass", result(self.rows, fr), fr)

    def test_reports_parity_and_deviation_counts(self):
        self.assertIn("Parity rows passing: 3 / 3", self.text)
        self.assertIn("Deviation rows passing: 1 / 1", self.text)
        self.assertIn("Pending: 0", self.text)

    def test_row_kind_comes_from_the_verification_level(self):
        self.assertEqual("parity", self.rows["FR-01"]["Kind"])
        self.assertEqual("deviation (ADR-0019)", self.rows["FR-02"]["Kind"])

    def test_non_contract_level_is_not_applicable(self):
        self.assertEqual("n/a (Design review)", result(self.rows, "FR-05"))

    def test_nfr_rows_are_ignored(self):
        self.assertNotIn("NFR-01", self.text)


class FailCase(unittest.TestCase):
    def setUp(self):
        self.code, self.rows, self.text = run_case("fail")

    def test_failures_errors_skips_and_missing_tests_are_gaps(self):
        self.assertEqual(1, self.code)
        self.assertEqual("Fail", result(self.rows, "FR-01"))
        self.assertEqual("Fail", result(self.rows, "FR-02"))
        self.assertEqual("No test", result(self.rows, "FR-03"))
        self.assertEqual("Skipped", result(self.rows, "FR-04"))
        self.assertIn("Parity rows passing: 0 / 3", self.text)
        self.assertIn("Deviation rows passing: 0 / 1", self.text)


class MissingAdrCase(unittest.TestCase):
    def setUp(self):
        self.code, self.rows, self.text = run_case("missing_adr")

    def test_deviation_row_without_its_adr_fails(self):
        self.assertEqual("Fail (ADR prefix)", result(self.rows, "FR-02"))

    def test_parity_row_with_a_deviation_adr_fails(self):
        self.assertEqual("Fail (ADR prefix)", result(self.rows, "FR-01"))

    def test_adr_0004_alone_passes_on_a_parity_row(self):
        self.assertEqual("Pass", result(self.rows, "FR-03"))

    def test_one_bad_prefix_fails_the_row(self):
        self.assertEqual("Fail (ADR prefix)", result(self.rows, "FR-04"))

    def test_exit_code_is_one(self):
        self.assertEqual(1, self.code)


class PendingCase(unittest.TestCase):
    def setUp(self):
        self.code, self.rows, self.text = run_case("pending")

    def test_frs_whose_slices_are_all_pending_are_pending_not_gaps(self):
        self.assertEqual(0, self.code, self.text)
        for fr in ("FR-01", "FR-02", "FR-03"):
            self.assertEqual("Pending", result(self.rows, fr), fr)
        self.assertIn("Pending: 3", self.text)
        self.assertNotIn("## Gaps", self.text)

    def test_partly_pending_fr_is_judged_on_tests_that_ran_with_a_note(self):
        self.assertEqual("Pass", result(self.rows, "FR-04"))
        self.assertEqual("pending: catalog", self.rows["FR-04"]["Notes"])


class PendingGapCase(unittest.TestCase):
    def test_partly_pending_fr_with_no_test_that_ran_is_a_gap(self):
        code, rows, text = run_case("pending_gap")
        self.assertEqual(1, code)
        self.assertEqual("No test", result(rows, "FR-04"))
        self.assertIn("- FR-04", text)
        self.assertEqual("Pending", result(rows, "FR-01"))


class OnlyContractTestsCount(unittest.TestCase):
    def test_a_unit_test_with_an_fr_display_name_is_not_evidence(self):
        code, rows, text = run_case("non_contract")
        self.assertEqual(1, code)
        self.assertEqual("No test", result(rows, "FR-01"))
        self.assertNotIn("SomeUnitTests", text)
        self.assertEqual("Pass", result(rows, "FR-02"))


class UnknownFrIds(unittest.TestCase):
    def test_an_fr_id_not_in_the_requirements_fails_the_report(self):
        code, rows, text = run_case("unknown_fr")
        self.assertEqual(1, code)
        self.assertIn("## Unknown FR IDs", text)
        self.assertIn("- FR-99: FixtureContractTest: [FR-99] has a typo in its FR ID", text)
        self.assertEqual("Pass", result(rows, "FR-01"))


class GeneratedAt(unittest.TestCase):
    def run_pass(self, extra_args=(), env_extra=None):
        env = {k: v for k, v in os.environ.items() if k != "SOURCE_DATE_EPOCH"}
        env.update(env_extra or {})
        with tempfile.TemporaryDirectory() as tmp:
            out = os.path.join(tmp, "matrix.md")
            subprocess.run(
                [sys.executable, "-I", SCRIPT, "--root", os.path.join(TESTDATA, "pass"), "--out", out, *extra_args],
                capture_output=True, text=True, check=False, env=env,
            )
            with open(out, encoding="utf-8") as f:
                return f.read()

    def test_generated_at_option_fixes_the_timestamp(self):
        first = self.run_pass(["--generated-at", "2026-01-15 10:00 UTC"])
        second = self.run_pass(["--generated-at", "2026-01-15 10:00 UTC"])
        self.assertIn("_Generated 2026-01-15 10:00 UTC by", first)
        self.assertEqual(first, second)

    def test_source_date_epoch_fixes_the_timestamp(self):
        text = self.run_pass(env_extra={"SOURCE_DATE_EPOCH": "1768471200"})
        self.assertIn("_Generated 2026-01-15 10:00 UTC by", text)


class AdrPrefixRule(unittest.TestCase):
    def test_parity_accepts_no_adr_or_adr_0004_alone(self):
        self.assertTrue(em.adr_prefix_ok(None, []))
        self.assertTrue(em.adr_prefix_ok(None, ["ADR-0004"]))
        self.assertFalse(em.adr_prefix_ok(None, ["ADR-0019"]))
        self.assertFalse(em.adr_prefix_ok(None, ["ADR-0004", "ADR-0004"]))

    def test_deviation_needs_its_adr_first_optionally_followed_by_adr_0004(self):
        self.assertTrue(em.adr_prefix_ok("ADR-0019", ["ADR-0019"]))
        self.assertTrue(em.adr_prefix_ok("ADR-0019", ["ADR-0019", "ADR-0004"]))
        self.assertFalse(em.adr_prefix_ok("ADR-0019", []))
        self.assertFalse(em.adr_prefix_ok("ADR-0019", ["ADR-0004"]))
        self.assertFalse(em.adr_prefix_ok("ADR-0019", ["ADR-0004", "ADR-0019"]))
        self.assertFalse(em.adr_prefix_ok("ADR-0019", ["ADR-0010"]))

    def test_adr_0004_row_accepts_adr_0004_once(self):
        self.assertTrue(em.adr_prefix_ok("ADR-0004", ["ADR-0004"]))
        self.assertFalse(em.adr_prefix_ok("ADR-0004", []))


class NameParsing(unittest.TestCase):
    def test_reads_fr_and_adrs_from_the_leading_prefix_only(self):
        self.assertEqual(("FR-07", ["ADR-0019", "ADR-0004"]),
                         em.parse_name("[FR-07][ADR-0019][ADR-0004] searches"))
        self.assertEqual(("FR-03", []), em.parse_name("[FR-03] mentions FR-09 and [ADR-0010] later"))
        self.assertIsNone(em.parse_name("csrfTokenIsNotIssuedAsACookie"))


class SliceMapParsing(unittest.TestCase):
    def test_expands_ranges_strips_brackets_and_ignores_journeys(self):
        spec = os.path.join(TESTDATA, "pass", "docs", "design-spec.md")
        slices = em.read_slice_map(spec)
        self.assertEqual({"shared"}, slices["FR-01"])
        self.assertEqual({"catalog"}, slices["FR-02"])
        self.assertEqual({"catalog"}, slices["FR-03"])
        self.assertEqual({"catalog", "cart"}, slices["FR-04"])
        self.assertNotIn("FR-05", slices)

    def test_real_map_covers_fr_01_to_75(self):
        spec = os.path.join(HERE, "..", "docs", "design-spec.md")
        slices = em.read_slice_map(spec)
        self.assertEqual({f"FR-{n:02d}" for n in range(1, 76)}, set(slices))
        self.assertEqual({"catalog", "cart", "signon", "customer", "order"}, slices["FR-19"])

    def test_reads_contract_pending_from_the_pom(self):
        pom = os.path.join(TESTDATA, "pending", "app", "pom.xml")
        self.assertEqual({"shared", "catalog"}, em.read_pending(pom))
        self.assertEqual(set(), em.read_pending(os.path.join(TESTDATA, "pass", "app", "pom.xml")))


if __name__ == "__main__":
    unittest.main()
