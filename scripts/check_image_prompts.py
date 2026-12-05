#!/usr/bin/env python3
"""Check that docs/image-prompts.md lists exactly the legacy image paths, with their pixel sizes (T-IMG-PROMPTS).

Reads only file names and the 10-byte GIF header (signature, width, height) of each legacy image: the image
contents are never decoded (ADR-0025). Only the table under the "## Prompt list" heading is checked.

Usage: python3 scripts/check_image_prompts.py [--doc docs/image-prompts.md] [--images <legacy images dir>]
Exit code 1 if a path is missing, extra, listed twice, or has the wrong size.
Tests: python3 -m unittest discover -s scripts -v
"""
import argparse
import os
import re
import struct
import sys

DEFAULT_DOC = "docs/image-prompts.md"
DEFAULT_IMAGES = "legacy/petstore1.3.1_02/src/apps/petstore/src/docroot/images"
SECTION = "## Prompt list"
ROW_RE = re.compile(r"^\|\s*`(images/[^`]+)`\s*\|\s*(\d+)x(\d+)\s*\|")


def gif_size(path):
    """(width, height) from the GIF header; nothing past byte 10 is read."""
    with open(path, "rb") as f:
        header = f.read(10)
    if len(header) < 10 or header[:6] not in (b"GIF87a", b"GIF89a"):
        raise ValueError(f"{path} is not a GIF")
    return struct.unpack("<HH", header[6:10])


def read_list(text):
    """{path: (width, height)} from the rows of the prompt-list table."""
    rows, inside = {}, False
    for line in text.splitlines():
        if line.startswith("## "):
            inside = line.strip() == SECTION
            continue
        m = ROW_RE.match(line) if inside else None
        if m:
            path = m.group(1)
            if path in rows:
                raise ValueError(f"listed twice: {path}")
            rows[path] = (int(m.group(2)), int(m.group(3)))
    return rows


def check(doc_path, images_dir):
    with open(doc_path, encoding="utf-8") as f:
        listed = read_list(f.read())
    legacy = {f"images/{n}": gif_size(os.path.join(images_dir, n)) for n in sorted(os.listdir(images_dir))}
    problems = []
    problems += [f"missing from the list: {p}" for p in sorted(set(legacy) - set(listed))]
    problems += [f"not a legacy file: {p}" for p in sorted(set(listed) - set(legacy))]
    for path in sorted(set(listed) & set(legacy)):
        if listed[path] != legacy[path]:
            (lw, lh), (gw, gh) = listed[path], legacy[path]
            problems.append(f"{path}: list says {lw}x{lh}, GIF header says {gw}x{gh}")
    return len(legacy), problems


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--doc", default=DEFAULT_DOC)
    ap.add_argument("--images", default=DEFAULT_IMAGES)
    args = ap.parse_args()
    count, problems = check(args.doc, args.images)
    if problems:
        print("\n".join(problems))
        return 1
    print(f"{count} paths match the legacy file names and GIF header sizes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
