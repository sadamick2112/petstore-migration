"""T-IMG-CHECK (repurposed 2026-12-05, ADR-0025 addendum): the committed images are the labeled placeholders.

The owner dropped the generated replacement images, so the app's images are the placeholders. Original images are
served only locally, through the legacy-images profile. This test checks the committed folder
app/src/main/resources/static/images against docs/image-prompts.md:
  - every listed path (42 legacy paths and the additions) is present, with its format and size, and nothing else;
  - every file is labeled as a generated placeholder (its GIF/JPEG comment), so no original artwork is committed.
Run: .venv/bin/python3 -m unittest discover -s scripts -v (needs Pillow).
"""

import os
import unittest

import check_image_prompts as cip
import make_placeholder_images as mpi

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..")
DOC = os.path.join(ROOT, "docs", "image-prompts.md")
IMAGES = os.path.join(ROOT, "app", "src", "main", "resources", "static", "images")


class CommittedImages(unittest.TestCase):
    def test_every_listed_path_is_present_with_its_format_and_size(self):
        matched, added, problems = cip.check(DOC, IMAGES, with_additions=True)
        self.assertEqual([], problems)
        self.assertEqual(42, matched)
        self.assertEqual(1, added)

    def test_every_committed_image_is_a_labeled_placeholder(self):
        names = sorted(os.listdir(IMAGES))
        unlabeled = [n for n in names if not mpi.is_placeholder(os.path.join(IMAGES, n))]
        self.assertEqual(43, len(names))
        self.assertEqual([], unlabeled, "committed images without the placeholder label")


if __name__ == "__main__":
    unittest.main()
