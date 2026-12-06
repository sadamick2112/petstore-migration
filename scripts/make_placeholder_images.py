#!/usr/bin/env python3
"""Create the placeholder images at every legacy image path (ADR-0025 addenda, owner requests 2026-12-05).

For each row of the "## Prompt list" and "## Additions (not legacy files)" tables in docs/image-prompts.md, this
writes a flat tile of exactly the listed pixel size, as a GIF (or a JPEG for a .jpg path): a per-category color, the row's Subject text and, where there is room, the word "placeholder".
Each file carries a comment that marks it as a generated placeholder. The legacy images are never opened: the paths,
sizes and subjects come from the list only.

The placeholders are the app's images: the owner dropped the generated replacements (2026-12-05). The originals are
served only locally, by the legacy-images profile. A file that does not carry this script's comment is never
overwritten.

Requires Pillow (script-only tool; not an app dependency).
Usage: python3 scripts/make_placeholder_images.py [--doc docs/image-prompts.md]
                                                 [--out app/src/main/resources/static/images]
Tests: .venv/bin/python3 -m unittest discover -s scripts -v (the image tests need Pillow; README)
"""
import argparse
import os
import re
import sys

from PIL import Image, ImageDraw, ImageFont

DEFAULT_DOC = "docs/image-prompts.md"
DEFAULT_OUT = "app/src/main/resources/static/images"
SECTIONS = ("## Prompt list", "## Additions (not legacy files)")
ROW_RE = re.compile(r"^\|\s*`images/([^`]+)`\s*\|\s*(\d+)x(\d+)\s*\|\s*([^|]+?)\s*\|")
COMMENT = "Generated placeholder, not the legacy artwork (ADR-0025). Subject: {subject}"
MARK = b"Generated placeholder"

# Fill colors per category (RGB); OTHER covers the logo, flags, buttons, separator, map, frog and rat.
COLORS = {
    "BIRDS": (255, 214, 102),
    "CATS": (244, 162, 97),
    "DOGS": (142, 202, 230),
    "FISH": (111, 207, 151),
    "REPTILES": (181, 151, 214),
    "OTHER": (210, 210, 210),
}
# File-name prefixes per category (banner_<category>.gif and <category>_icon.gif included).
PREFIXES = [
    ("BIRDS", ("bird", "banner_birds")),
    ("CATS", ("cat", "banner_cats")),
    ("DOGS", ("dog", "banner_dogs")),
    ("FISH", ("fish", "banner_fish")),
    ("REPTILES", ("lizard", "reptiles", "banner_reptiles")),
]
TEXT = (40, 40, 40)
BORDER_DARKEN = 0.75


def read_rows(doc_text):
    """[(file name, width, height, subject)] from the prompt-list and additions tables."""
    rows, inside = [], False
    for line in doc_text.splitlines():
        if line.startswith("## "):
            inside = line.strip() in SECTIONS
            continue
        m = ROW_RE.match(line) if inside else None
        if m:
            rows.append((m.group(1), int(m.group(2)), int(m.group(3)), m.group(4).strip()))
    return rows


def category(name):
    for cat, prefixes in PREFIXES:
        if name.startswith(prefixes):
            return cat
    return "OTHER"


def _font(size):
    try:
        return ImageFont.load_default(size=size)  # Pillow >= 10.1: scalable built-in font
    except TypeError:
        return ImageFont.load_default()


def _fit(draw, lines, width, height):
    """Largest font (and the lines) that fit the box, or None."""
    for size in range(min(18, height), 5, -1):
        font = _font(size)
        boxes = [draw.textbbox((0, 0), ln, font=font) for ln in lines]
        w = max(b[2] - b[0] for b in boxes)
        h = sum(b[3] - b[1] for b in boxes) + 2 * (len(lines) - 1)
        if w <= width - 4 and h <= height - 4:
            return font, boxes
    return None


def render(width, height, subject, name):
    fill = COLORS[category(name)]
    img = Image.new("RGB", (width, height), fill)
    draw = ImageDraw.Draw(img)
    if width >= 3 and height >= 3:
        border = tuple(int(c * BORDER_DARKEN) for c in fill)
        draw.rectangle([0, 0, width - 1, height - 1], outline=border)
    for lines in ([subject, "placeholder"], [subject]):
        fit = _fit(draw, lines, width, height)
        if fit:
            font, boxes = fit
            total = sum(b[3] - b[1] for b in boxes) + 2 * (len(lines) - 1)
            y = (height - total) // 2
            for ln, b in zip(lines, boxes):
                x = (width - (b[2] - b[0])) // 2 - b[0]
                draw.text((x, y - b[1]), ln, fill=TEXT, font=font)
                y += b[3] - b[1] + 2
            break
    return img


def is_placeholder(path):
    with Image.open(path) as im:
        comment = im.info.get("comment", b"")
    return MARK in (comment if isinstance(comment, bytes) else comment.encode())


def generate(doc_path, out_dir):
    with open(doc_path, encoding="utf-8") as f:
        rows = read_rows(f.read())
    os.makedirs(out_dir, exist_ok=True)
    written, skipped = [], []
    for name, width, height, subject in rows:
        path = os.path.join(out_dir, name)
        if os.path.exists(path) and not is_placeholder(path):
            skipped.append(name)
            continue
        img = render(width, height, subject, name)
        comment = COMMENT.format(subject=subject).encode("utf-8")
        if name.lower().endswith((".jpg", ".jpeg")):
            img.save(path, format="JPEG", quality=90, comment=comment)
        else:
            img.convert("P", palette=Image.Palette.ADAPTIVE, colors=64).save(path, format="GIF", comment=comment)
        written.append(name)
    return written, skipped


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--doc", default=DEFAULT_DOC)
    ap.add_argument("--out", default=DEFAULT_OUT)
    args = ap.parse_args()
    written, skipped = generate(args.doc, args.out)
    print(f"{len(written)} placeholders written to {args.out}; {len(skipped)} owner images kept"
          + (f": {', '.join(skipped)}" if skipped else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main())
