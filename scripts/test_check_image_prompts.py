"""Tests for check_image_prompts.py (T-IMG-PROMPTS). Run: .venv/bin/python3 -m unittest discover -s scripts -v (the image tests need Pillow; README)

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


DOC_WITH_ADDITION = DOC.replace(
    "## Subjects to confirm",
    """## Additions (not legacy files)

| Path | Size (px) | Subject | Subject source | Prompt |
|---|---|---|---|---|
| `images/fish1.jpg` | 120x90 | Angelfish | seed | Flat vector angelfish |

## Subjects to confirm""",
)


def write_jpeg(directory, name, width, height):
    """A minimal JPEG header: SOI, an APP0 segment, then SOF0 with the size (no image data)."""
    app0 = b"\xff\xe0" + struct.pack(">H", 16) + b"JFIF\x00" + bytes(9)
    sof0 = b"\xff\xc0" + struct.pack(">HBHHB", 11, 8, height, width, 1) + bytes(3)
    with open(os.path.join(directory, name), "wb") as f:
        f.write(b"\xff\xd8" + app0 + sof0)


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


class Additions(Fixture):
    def setUp(self):
        super().setUp()
        write_gif(self.images, "bird1.gif", 120, 90)
        write_gif(self.images, "us_flag.gif", 22, 15)
        self.write_doc(DOC_WITH_ADDITION)

    def run_with_additions(self):
        return subprocess.run(
            [sys.executable, "-I", SCRIPT, "--doc", self.doc, "--images", self.images, "--with-additions"],
            capture_output=True,
            text=True,
            check=False,
        )

    def test_additions_are_read_from_their_own_section(self):
        self.assertEqual({"images/fish1.jpg": (120, 90)}, cip.read_additions(DOC_WITH_ADDITION))
        self.assertNotIn("images/fish1.jpg", cip.read_list(DOC_WITH_ADDITION))

    def test_legacy_check_passes_when_the_addition_is_not_a_legacy_file(self):
        proc = self.run_script()
        self.assertEqual(0, proc.returncode, proc.stdout)

    def test_legacy_check_fails_if_an_addition_is_a_legacy_file(self):
        write_jpeg(self.images, "fish1.jpg", 120, 90)
        proc = self.run_script()
        self.assertEqual(1, proc.returncode)
        self.assertIn("addition is a legacy file: images/fish1.jpg", proc.stdout)

    def test_app_check_needs_the_addition_at_its_size(self):
        proc = self.run_with_additions()
        self.assertEqual(1, proc.returncode)
        self.assertIn("missing from the folder: images/fish1.jpg", proc.stdout)
        write_jpeg(self.images, "fish1.jpg", 100, 90)
        proc = self.run_with_additions()
        self.assertIn("images/fish1.jpg: list says 120x90, JPEG header says 100x90", proc.stdout)
        write_jpeg(self.images, "fish1.jpg", 120, 90)
        proc = self.run_with_additions()
        self.assertEqual(0, proc.returncode, proc.stdout)
        self.assertIn("2 paths match", proc.stdout)
        self.assertIn("1 addition matches", proc.stdout)

    def test_an_addition_that_repeats_a_listed_path_fails(self):
        doc = DOC_WITH_ADDITION.replace("`images/fish1.jpg` | 120x90", "`images/bird1.gif` | 120x90")
        with self.assertRaisesRegex(ValueError, "listed twice: images/bird1.gif"):
            cip.read_all(doc)


class HeaderOnly(Fixture):
    def test_reads_only_the_ten_byte_header(self):
        write_gif(self.images, "bird1.gif", 120, 90)
        self.assertEqual((120, 90), cip.gif_size(os.path.join(self.images, "bird1.gif")))

    def test_reads_the_jpeg_size_from_its_sof_segment(self):
        write_jpeg(self.images, "fish1.jpg", 120, 90)
        self.assertEqual((120, 90), cip.image_size(os.path.join(self.images, "fish1.jpg")))

    def test_rejects_a_file_that_is_not_a_gif(self):
        with open(os.path.join(self.images, "x.gif"), "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n\x00\x00")
        with self.assertRaisesRegex(ValueError, "not a GIF"):
            cip.gif_size(os.path.join(self.images, "x.gif"))


if __name__ == "__main__":
    unittest.main()
