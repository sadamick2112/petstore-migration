#!/usr/bin/env python3
"""Check that docs/image-prompts.md lists exactly the legacy image paths, with their pixel sizes (T-IMG-PROMPTS).

Reads only file names and image headers (the GIF header; the JPEG SOF segment): the image contents are never decoded
(ADR-0025). Two tables are read:
  "## Prompt list"                    the legacy image paths;
  "## Additions (not legacy files)"   new paths the seed names but legacy never shipped (e.g. images/fish1.jpg).

Default mode (the legacy images folder): the folder holds exactly the prompt-list paths, and no addition.
--with-additions (the app's images folder): the folder holds exactly the prompt-list paths plus the additions.

Usage: python3 scripts/check_image_prompts.py [--doc docs/image-prompts.md] [--images <images dir>] [--with-additions]
Exit code 1 if a path is missing, extra, listed twice, or has the wrong size.
Tests: .venv/bin/python3 -m unittest discover -s scripts -v (the image tests need Pillow; README)
"""
import argparse
import os
import re
import struct
import sys

DEFAULT_DOC = "docs/image-prompts.md"
DEFAULT_IMAGES = "legacy/petstore1.3.1_02/src/apps/petstore/src/docroot/images"
SECTION = "## Prompt list"
ADDITIONS = "## Additions (not legacy files)"
SOF_MARKERS = {0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF}
ROW_RE = re.compile(r"^\|\s*`(images/[^`]+)`\s*\|\s*(\d+)x(\d+)\s*\|")


def gif_size(path):
    """(width, height) from the GIF header; nothing past byte 10 is read."""
    with open(path, "rb") as f:
        header = f.read(10)
    if len(header) < 10 or header[:6] not in (b"GIF87a", b"GIF89a"):
        raise ValueError(f"{path} is not a GIF")
    return struct.unpack("<HH", header[6:10])


def jpeg_size(path):
    """(width, height) from the first JPEG SOF segment; the compressed data is not read."""
    with open(path, "rb") as f:
        if f.read(2) != b"\xff\xd8":
            raise ValueError(f"{path} is not a JPEG")
        while True:
            marker = f.read(2)
            if len(marker) < 2 or marker[0] != 0xFF:
                raise ValueError(f"{path}: no SOF segment")
            (length,) = struct.unpack(">H", f.read(2))
            if marker[1] in SOF_MARKERS:
                _, height, width = struct.unpack(">BHH", f.read(5))
                return width, height
            f.seek(length - 2, 1)


def image_size(path):
    if path.lower().endswith((".jpg", ".jpeg")):
        return jpeg_size(path)
    return gif_size(path)


def _kind(path):
    return "JPEG" if path.lower().endswith((".jpg", ".jpeg")) else "GIF"


def read_list(text, section=SECTION):
    """{path: (width, height)} from the rows of one table (the prompt list by default)."""
    rows, inside = {}, False
    for line in text.splitlines():
        if line.startswith("## "):
            inside = line.strip() == section
            continue
        m = ROW_RE.match(line) if inside else None
        if m:
            path = m.group(1)
            if path in rows:
                raise ValueError(f"listed twice: {path}")
            rows[path] = (int(m.group(2)), int(m.group(3)))
    return rows


def read_additions(text):
    return read_list(text, ADDITIONS)


def read_all(text):
    """Prompt list plus additions; a path in both is an error."""
    listed, additions = read_list(text), read_additions(text)
    for path in additions:
        if path in listed:
            raise ValueError(f"listed twice: {path}")
    return {**listed, **additions}


def check(doc_path, images_dir, with_additions=False):
    with open(doc_path, encoding="utf-8") as f:
        text = f.read()
    listed, additions = read_list(text), read_additions(text)
    read_all(text)
    files = {f"images/{n}": image_size(os.path.join(images_dir, n)) for n in sorted(os.listdir(images_dir))}
    problems = []
    if with_additions:
        expected = {**listed, **additions}
        problems += [f"missing from the folder: {p}" for p in sorted(set(expected) - set(files))]
        problems += [f"not in the list: {p}" for p in sorted(set(files) - set(expected))]
    else:
        expected = listed
        problems += [f"addition is a legacy file: {p}" for p in sorted(set(additions) & set(files))]
        problems += [f"missing from the list: {p}" for p in sorted(set(files) - set(listed) - set(additions))]
        problems += [f"not a legacy file: {p}" for p in sorted(set(listed) - set(files))]
    for path in sorted(set(expected) & set(files)):
        if expected[path] != files[path]:
            (lw, lh), (gw, gh) = expected[path], files[path]
            problems.append(f"{path}: list says {lw}x{lh}, {_kind(path)} header says {gw}x{gh}")
    matched = len(set(listed) & set(files))
    added = len(set(additions) & set(files)) if with_additions else 0
    return matched, added, problems


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--doc", default=DEFAULT_DOC)
    ap.add_argument("--images", default=DEFAULT_IMAGES)
    ap.add_argument("--with-additions", action="store_true", help="the folder must also hold the additions")
    args = ap.parse_args()
    count, added, problems = check(args.doc, args.images, args.with_additions)
    if problems:
        print("\n".join(problems))
        return 1
    message = f"{count} paths match the legacy file names and GIF header sizes"
    if args.with_additions:
        message += f"; {added} addition{'s' if added != 1 else ''} match{'es' if added == 1 else ''}"
    print(message)
    return 0


if __name__ == "__main__":
    sys.exit(main())
