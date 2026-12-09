"""Tests for make_mongo_seed.py (T-MONGO-SPIKE, ADR-0024 addendum). Run: .venv/bin/python3 -m unittest discover -s scripts -v

The generator turns the catalog seed SQL (V10_1) into MongoDB Extended JSON documents shaped as in design-spec §14.
"""

import json
import os
import tempfile
import unittest

import make_mongo_seed as ms

SQL = """-- DEMO DATA
INSERT INTO category (catid) VALUES ('FISH');
INSERT INTO category_details (catid, locale, name, image, descn) VALUES ('FISH', 'en_US', 'Fish', 'fish_icon.gif', NULL);
INSERT INTO category_details (catid, locale, name, image, descn) VALUES ('FISH', 'ja_JP', '魚', 'fish_icon.gif', NULL);
INSERT INTO product (productid, catid) VALUES ('FI-SW-01', 'FISH');
INSERT INTO product_details (productid, locale, name, image, descn) VALUES ('FI-SW-01', 'en_US', 'Angelfish', 'fish1.jpg', 'Salt Water fish from Australia');
INSERT INTO item (itemid, productid) VALUES ('EST-1', 'FI-SW-01');
INSERT INTO item_details (itemid, locale, listprice, unitcost, image, descn, attr1, attr2, attr3, attr4, attr5) VALUES ('EST-1', 'en_US', 16.50, 10, 'fish3.gif', 'It''s, (big); fish', 'Large', NULL, NULL, NULL, NULL);
INSERT INTO item_details (itemid, locale, listprice, unitcost, image, descn, attr1, attr2, attr3, attr4, attr5) VALUES ('EST-1', 'ja_JP', 1951, 1551, 'fish3.gif', '日本産の淡水魚', '大', '優しい', NULL, NULL, NULL);
"""


class Parse(unittest.TestCase):
    def test_values_keep_quotes_commas_nulls_and_unicode(self):
        rows = ms.parse_inserts(SQL)
        self.assertEqual(8, len(rows))
        table, row = rows[6]
        self.assertEqual("item_details", table)
        self.assertEqual("It's, (big); fish", row["descn"])
        self.assertIsNone(row["attr2"])
        self.assertEqual("16.50", row["listprice"])
        self.assertEqual("日本産の淡水魚", rows[7][1]["descn"])

    def test_rejects_a_statement_it_does_not_understand(self):
        with self.assertRaises(ValueError):
            ms.parse_inserts("DELETE FROM item;\n")


class Documents(unittest.TestCase):
    def setUp(self):
        self.seed = ms.documents(ms.parse_inserts(SQL))

    def test_category_details_are_embedded_per_locale(self):
        self.assertEqual(
            [{"_id": "FISH", "details": {
                "en_US": {"name": "Fish", "image": "fish_icon.gif", "descn": None},
                "ja_JP": {"name": "魚", "image": "fish_icon.gif", "descn": None}}}],
            self.seed["categories"])

    def test_product_has_category_and_details(self):
        product = self.seed["products"][0]
        self.assertEqual("FI-SW-01", product["_id"])
        self.assertEqual("FISH", product["categoryId"])
        self.assertEqual("Angelfish", product["details"]["en_US"]["name"])

    def test_item_has_category_decimal128_prices_at_scale_2_and_five_attrs(self):
        item = self.seed["items"][0]
        self.assertEqual("FI-SW-01", item["productId"])
        self.assertEqual("FISH", item["categoryId"])
        en = item["details"]["en_US"]
        self.assertEqual({"$numberDecimal": "16.50"}, en["listPrice"])
        self.assertEqual({"$numberDecimal": "10.00"}, en["unitCost"])
        self.assertEqual(["Large", None, None, None, None], en["attrs"])
        self.assertEqual({"$numberDecimal": "1951.00"}, item["details"]["ja_JP"]["listPrice"])

    def test_details_of_an_unknown_parent_are_an_error(self):
        with self.assertRaises(ValueError):
            ms.documents(ms.parse_inserts(
                "INSERT INTO category_details (catid, locale, name, image, descn) VALUES ('X', 'en_US', 'X', NULL, NULL);"))

    def test_output_is_labeled_demo_data(self):
        self.assertIn("DEMO DATA", self.seed["_comment"])


class Cli(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.sql = os.path.join(self.tmp.name, "seed.sql")
        self.out = os.path.join(self.tmp.name, "out", "seed.json")
        with open(self.sql, "w", encoding="utf-8") as f:
            f.write(SQL)

    def tearDown(self):
        self.tmp.cleanup()

    def test_writes_then_check_passes(self):
        self.assertEqual(0, ms.main(["--sql", self.sql, "--out", self.out]))
        with open(self.out, encoding="utf-8") as f:
            self.assertEqual("FISH", json.load(f)["categories"][0]["_id"])
        self.assertEqual(0, ms.main(["--sql", self.sql, "--out", self.out, "--check"]))

    def test_check_fails_on_drift_and_writes_nothing(self):
        os.makedirs(os.path.dirname(self.out))
        with open(self.out, "w", encoding="utf-8") as f:
            f.write("{}\n")
        self.assertEqual(1, ms.main(["--sql", self.sql, "--out", self.out, "--check"]))
        with open(self.out, encoding="utf-8") as f:
            self.assertEqual("{}\n", f.read())


if __name__ == "__main__":
    unittest.main()
