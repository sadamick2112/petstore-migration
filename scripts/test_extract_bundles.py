"""Tests for the write guard of extract_bundles.py (review finding S1). Run: .venv/bin/python3 -m unittest discover -s scripts -v (README)

The generated contract text tables (app/src/test/resources/contract/text/) are locked test fixtures once the contract
suite is approved. The script must never rewrite them silently: --check writes nothing, and a write that would change
a file under contract/ is refused unless .claude/TESTS_UNLOCKED exists. These tests use a temporary root and do not
need legacy/.
"""

import os
import tempfile
import unittest

import extract_bundles as eb

TABLE = "app/src/test/resources/contract/text/en_US.tsv"
BUNDLE = "app/src/main/resources/messages.properties"


class Guard(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name

    def tearDown(self):
        self.tmp.cleanup()

    def put(self, rel, text):
        path = os.path.join(self.root, rel)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            f.write(text)

    def read(self, rel):
        with open(os.path.join(self.root, rel), encoding="utf-8") as f:
            return f.read()

    def unlock(self):
        self.put(".claude/TESTS_UNLOCKED", "")

    def test_check_mode_reports_differences_and_writes_nothing(self):
        self.put(BUNDLE, "old\n")
        result = eb.apply_outputs(self.root, {BUNDLE: "new\n", TABLE: "t\n"}, check=True)
        self.assertEqual([BUNDLE, TABLE], result.changed)
        self.assertEqual("old\n", self.read(BUNDLE))
        self.assertFalse(os.path.exists(os.path.join(self.root, TABLE)))

    def test_check_mode_with_no_difference_reports_nothing(self):
        self.put(BUNDLE, "same\n")
        result = eb.apply_outputs(self.root, {BUNDLE: "same\n"}, check=True)
        self.assertEqual([], result.changed)

    def test_a_locked_contract_table_that_would_change_blocks_every_write(self):
        self.put(BUNDLE, "old\n")
        self.put(TABLE, "locked\n")
        result = eb.apply_outputs(self.root, {BUNDLE: "new\n", TABLE: "changed\n"}, check=False)
        self.assertEqual([TABLE], result.refused)
        self.assertEqual("locked\n", self.read(TABLE))
        self.assertEqual("old\n", self.read(BUNDLE))

    def test_an_unchanged_contract_table_does_not_need_the_unlock(self):
        self.put(TABLE, "same\n")
        result = eb.apply_outputs(self.root, {BUNDLE: "new\n", TABLE: "same\n"}, check=False)
        self.assertEqual([], result.refused)
        self.assertEqual([BUNDLE], result.changed)
        self.assertEqual("new\n", self.read(BUNDLE))

    def test_with_the_unlock_a_contract_table_is_written(self):
        self.unlock()
        self.put(TABLE, "old\n")
        result = eb.apply_outputs(self.root, {TABLE: "new\n"}, check=False)
        self.assertEqual([], result.refused)
        self.assertEqual("new\n", self.read(TABLE))


if __name__ == "__main__":
    unittest.main()
