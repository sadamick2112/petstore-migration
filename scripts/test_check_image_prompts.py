"""Tests for check_image_prompts.py (T-IMG-PROMPTS). Run: python3 -m unittest discover -s scripts -v

Fixtures are built in a temporary directory: fake GIF files that hold only a 10-byte header (signature and size).
"""

import os
import struct
import subprocess
import sys
import tempfile
import unittest

import check_image_prompts as cip

HERE = os.path.dirname(os.path.abspath(__file__))
SCRIPT = os.path.join(HERE, "check_image_prompts.py")

DOC = """# Image prompts

## Prompt list

| Path | Size (px) | Subject | Subject source | Prompt |
|---|---|---|---|---|
| `images/bird1.gif` | 120x90 | a finch | seed | Flat vector finch |
| `images/us_flag.gif` | 22x15 | the US flag | code | Flat vector US flag |

## Subjects to confirm

| Path | Owner's subject |
|---|---|
| `images/zz_not_in_the_list.gif` | |
"""


def write_gif(directory, name, width, height):
    with open(os.path.join(directory, name), "wb") as f:
        f.write(b"GIF89a" + struct.pack("<HH", width, height))


class Fixture(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.images = os.path.join(self.tmp.name, "images")
        os.makedirs(self.images)
        self.doc = os.path.join(self.tmp.name, "image-prompts.md")

    def tearDown(self):
        self.tmp.cleanup()

    def write_doc(self, text=DOC):
        with open(self.doc, "w", encoding="utf-8") as f:
            f.write(text)

    def run_script(self):
        return subprocess.run(
            [sys.executable, "-I", SCRIPT, "--doc", self.doc, "--images", self.images],
            capture_output=True,
            text=True,
            check=False,
        )


class Matches(Fixture):
    def test_paths_and_sizes_equal_the_legacy_files(self):
        write_gif(self.images, "bird1.gif", 120, 90)
        write_gif(self.images, "us_flag.gif", 22, 15)
        self.write_doc()
        proc = self.run_script()
        self.assertEqual(0, proc.returncode, proc.stdout + proc.stderr)
        self.assertIn("2 paths match", proc.stdout)

    def test_only_the_prompt_list_section_is_read(self):
        rows = cip.read_list(DOC)
        self.assertEqual({"images/bird1.gif": (120, 90), "images/us_flag.gif": (22, 15)}, rows)


class Mismatches(Fixture):
    def test_a_legacy_file_missing_from_the_list_fails(self):
        write_gif(self.images, "bird1.gif", 120, 90)
        write_gif(self.images, "us_flag.gif", 22, 15)
        write_gif(self.images, "cat1.gif", 120, 90)
        self.write_doc()
        proc = self.run_script()
        self.assertEqual(1, proc.returncode)
        self.assertIn("missing from the list: images/cat1.gif", proc.stdout)

    def test_a_listed_path_with_no_legacy_file_fails(self):
        write_gif(self.images, "bird1.gif", 120, 90)
        self.write_doc()
        proc = self.run_script()
        self.assertEqual(1, proc.returncode)
        self.assertIn("not a legacy file: images/us_flag.gif", proc.stdout)

    def test_a_wrong_size_fails(self):
        write_gif(self.images, "bird1.gif", 120, 90)
        write_gif(self.images, "us_flag.gif", 24, 16)
        self.write_doc()
        proc = self.run_script()
        self.assertEqual(1, proc.returncode)
        self.assertIn("images/us_flag.gif: list says 22x15, GIF header says 24x16", proc.stdout)

    def test_a_duplicate_row_fails(self):
        doc = DOC.replace(
            "| `images/us_flag.gif` | 22x15 |",
            "| `images/bird1.gif` | 120x90 | x | seed | x |\n| `images/us_flag.gif` | 22x15 |",
        )
        with self.assertRaisesRegex(ValueError, "listed twice: images/bird1.gif"):
            cip.read_list(doc)


class HeaderOnly(Fixture):
    def test_reads_only_the_ten_byte_header(self):
        write_gif(self.images, "bird1.gif", 120, 90)
        self.assertEqual((120, 90), cip.gif_size(os.path.join(self.images, "bird1.gif")))

    def test_rejects_a_file_that_is_not_a_gif(self):
        with open(os.path.join(self.images, "x.gif"), "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n\x00\x00")
        with self.assertRaisesRegex(ValueError, "not a GIF"):
            cip.gif_size(os.path.join(self.images, "x.gif"))


if __name__ == "__main__":
    unittest.main()
