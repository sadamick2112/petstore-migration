"""Tests for make_placeholder_images.py. Run: .venv/bin/python3 -m unittest discover -s scripts -v (needs Pillow; README)."""

import os
import tempfile
import unittest

from PIL import Image

import check_image_prompts as cip
import make_placeholder_images as mpi

HERE = os.path.dirname(os.path.abspath(__file__))
DOC = os.path.join(HERE, "..", "docs", "image-prompts.md")


class Generate(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.out = self.tmp.name

    def tearDown(self):
        self.tmp.cleanup()

    def test_every_listed_path_gets_an_image_of_the_listed_size(self):
        written, skipped = mpi.generate(DOC, self.out)
        with open(DOC, encoding="utf-8") as f:
            listed = cip.read_all(f.read())
        self.assertEqual(43, len(written))  # 42 legacy paths + the fish1.jpg addition
        self.assertEqual([], skipped)
        self.assertEqual(sorted(p.removeprefix("images/") for p in listed), sorted(os.listdir(self.out)))
        for path, size in listed.items():
            self.assertEqual(size, cip.image_size(os.path.join(self.out, path.removeprefix("images/"))), path)

    def test_the_fish1_addition_is_a_labeled_jpeg_placeholder(self):
        mpi.generate(DOC, self.out)
        with Image.open(os.path.join(self.out, "fish1.jpg")) as im:
            self.assertEqual("JPEG", im.format)
            self.assertEqual((120, 90), im.size)
            self.assertIn(b"Generated placeholder", im.info["comment"])
            self.assertIn(b"Subject: Angelfish", im.info["comment"])
        self.assertTrue(mpi.is_placeholder(os.path.join(self.out, "fish1.jpg")))

    def test_each_gif_is_labeled_as_a_generated_placeholder(self):
        mpi.generate(DOC, self.out)
        with Image.open(os.path.join(self.out, "bird1.gif")) as im:
            self.assertIn(b"Generated placeholder, not the legacy artwork", im.info["comment"])
            self.assertIn(b"Subject: Finch", im.info["comment"])

    def test_tiles_of_one_category_share_a_color_and_categories_differ(self):
        mpi.generate(DOC, self.out)

        def fill(name):
            with Image.open(os.path.join(self.out, name)) as im:
                return im.convert("RGB").getpixel((2, 2))

        self.assertEqual(fill("bird1.gif"), fill("banner_birds.gif"))
        self.assertEqual(fill("bird1.gif"), fill("birds_icon.gif"))
        self.assertNotEqual(fill("bird1.gif"), fill("cat1.gif"))
        self.assertEqual(mpi.COLORS["OTHER"], fill("us_flag.gif"))

    def test_an_owner_image_is_never_overwritten(self):
        owner = os.path.join(self.out, "dog1.gif")
        Image.new("RGB", (120, 90), (1, 2, 3)).save(owner, format="GIF")
        with open(owner, "rb") as f:
            before = f.read()
        written, skipped = mpi.generate(DOC, self.out)
        self.assertEqual(["dog1.gif"], skipped)
        self.assertEqual(42, len(written))
        with open(owner, "rb") as f:
            self.assertEqual(before, f.read())

    def test_rerunning_replaces_placeholders_with_identical_bytes(self):
        mpi.generate(DOC, self.out)
        with open(os.path.join(self.out, "splash.gif"), "rb") as f:
            first = f.read()
        written, _ = mpi.generate(DOC, self.out)
        self.assertEqual(43, len(written))
        with open(os.path.join(self.out, "splash.gif"), "rb") as f:
            self.assertEqual(first, f.read())


class Categories(unittest.TestCase):
    def test_category_comes_from_the_file_name(self):
        self.assertEqual("BIRDS", mpi.category("bird6.gif"))
        self.assertEqual("REPTILES", mpi.category("lizard3.gif"))
        self.assertEqual("REPTILES", mpi.category("reptiles_icon.gif"))
        self.assertEqual("FISH", mpi.category("banner_fish.gif"))
        self.assertEqual("OTHER", mpi.category("frog1.gif"))
        self.assertEqual("OTHER", mpi.category("banner_logo.gif"))


if __name__ == "__main__":
    unittest.main()
