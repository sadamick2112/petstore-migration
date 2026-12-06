#!/usr/bin/env python3
"""Extract the legacy screen text into message bundles and contract text tables (T-BUNDLES).

The legacy petstore has no resource bundles: each locale has its own JSP copies and screen definitions (AUD-62).
This script reads them (read-only) and writes:

  app/src/main/resources/messages.properties          base bundle (en_US) + strings new in this migration
  app/src/main/resources/messages_ja_JP.properties    ja_JP legacy text
  app/src/main/resources/messages_zh_CN.properties    zh_CN legacy text
  app/src/test/resources/contract/text/<locale>.tsv   legacy text per locale (key, text, source) for FR-19 tests
  app/src/test/resources/i18n/empty-keys.tsv          the keys allowed to be empty (ADR-0003 addendum)

How the text is mapped (scripts/bundles/map.txt):
  - Each JSP is reduced to an ordered list of visible text nodes (text between tags, alt attributes, button values,
    labels of value-only <waf:option/> tags). JSP comments, scriptlets, <style> blocks and EL output are dropped.
  - For each JSP and locale, map.txt lists one key per node in order ("_" skips a node, "_N" skips N nodes), so
    the alignment of ja/zh text to keys is explicit and reviewable. A key listed twice must have the same text both times.
  - A locale line "=en" means that locale's screen uses the shared English JSP (no bundle entry; the base text
    shows, as in legacy). The text table still records the English text for that locale.
  - Screen titles come from screendefinitions_<locale>.xml as <screen>.title.
  - Locale-only elements (ADR-0003 addendum, "empty = absent"): a key some locale lacks gets an empty value where a
    fallback would otherwise show another locale's text. Empty keys are written to empty-keys.tsv with evidence.
  - [fallback] lists keys a locale shows in the base text because its option values come from design-spec §8.
  - The [new] section holds strings new in this migration (design-spec §8 and §10); base bundle only (OOS-12).

Sources are written as P/docroot/<file>:<line>, where P/ is legacy/petstore1.3.1_02/src/apps/petstore/src/ (the
convention of docs/requirements.md).

Usage: python3 scripts/extract_bundles.py [--root .]      (fails if map.txt and the legacy files disagree)
"""
import argparse
import html
import os
import re
import sys

DOCROOT = "legacy/petstore1.3.1_02/src/apps/petstore/src/docroot"
MAP = "scripts/bundles/map.txt"
LOCALES = ("en_US", "ja_JP", "zh_CN")
LOCALE_DIR = {"en_US": "", "ja_JP": "ja/", "zh_CN": "zh/"}
SHORT = {"en": "en_US", "ja": "ja_JP", "zh": "zh_CN"}
BUNDLE = {
    "en_US": "app/src/main/resources/messages.properties",
    "ja_JP": "app/src/main/resources/messages_ja_JP.properties",
    "zh_CN": "app/src/main/resources/messages_zh_CN.properties",
}
TABLE_DIR = "app/src/test/resources/contract/text"
EMPTY_KEYS = "app/src/test/resources/i18n/empty-keys.tsv"
# Screens with no reachable URL in design-spec §2 (signon_create renders /create_user.jsp, which does not exist).
EXCLUDED_SCREENS = {"signon_create"}

TOKEN_RE = re.compile(r"<[^>]*>|[^<]+")
ATTR_RE = re.compile(r'\b(alt|value)\s*=\s*"([^"]*)"', re.I)


def _blank(m):
    return "\n" * m.group(0).count("\n")


def text_nodes(path):
    """Ordered visible text nodes of a JSP: [(line, text)]."""
    with open(path, "rb") as f:
        raw = f.read()
    try:
        s = raw.decode("utf-8")
    except UnicodeDecodeError:
        s = raw.decode("cp1252")  # the English JSPs' copyright comment ("réservés") is Latin-1
    s = re.sub(r"<%--.*?--%>", _blank, s, flags=re.S)
    s = re.sub(r"<%.*?%>", _blank, s, flags=re.S)
    s = re.sub(r"<style.*?</style>", _blank, s, flags=re.S | re.I)
    s = re.sub(r"<head>.*?</head>", _blank, s, flags=re.S | re.I)  # general_error.jsp nests a page head
    nodes = []
    for m in TOKEN_RE.finditer(s):
        tok = m.group(0)
        lead = len(tok) - len(tok.lstrip())
        line = s.count("\n", 0, m.start() + lead) + 1  # line of the first visible character
        if tok.startswith("<"):
            lower = tok.lower()
            for a in ATTR_RE.finditer(tok):
                name, value = a.group(1).lower(), " ".join(a.group(2).split())
                if not value or "${" in value:
                    continue
                if name == "alt":
                    nodes.append((line, value))
                elif re.search(r'type\s*=\s*"?(submit|button|reset)', lower):
                    nodes.append((line, value))
                elif lower.startswith("<waf:option") and tok.rstrip().endswith("/>"):
                    nodes.append((line, value))  # value-only option: the value is the visible label
        else:
            t = " ".join(html.unescape(tok).split())
            t = re.sub(r"^'>\s*", "", t)  # tail of an href='<c:out .../>' attribute
            if t and "${" not in t and t != "|":
                nodes.append((line, t))
    return nodes


def screen_titles(path):
    """{screen: (line, title)} from a screendefinitions file."""
    with open(path, encoding="utf-8") as f:
        s = f.read()
    titles = {}
    for m in re.finditer(r'<screen name="([^"]+)">(.*?)</screen>', s, re.S):
        t = re.search(r'key="title" value="([^"]*)"', m.group(2))
        if t:
            line = s.count("\n", 0, m.start(2) + t.start()) + 1
            titles[m.group(1)] = (line, t.group(1))
    return titles


def parse_map(path):
    """Returns (sections {jsp: {short locale: [keys] or '=en'}}, new strings [(key, value)])."""
    sections, new, current = {}, [], None
    with open(path, encoding="utf-8") as f:
        for raw in f:
            line = raw.strip()
            if not line or line.startswith("#"):
                continue
            m = re.fullmatch(r"\[(.+)\]", line)
            if m:
                current = m.group(1)
                if current != "new":
                    sections[current] = {}
                continue
            if current == "new":
                key, _, value = line.partition("=")
                new.append((key.strip(), value.strip()))
                continue
            loc, _, rest = line.partition(":")
            if loc.strip() not in SHORT:
                raise SystemExit(f"{path}: bad line {raw!r}")
            rest = rest.strip()
            entry = sections[current].setdefault(loc.strip(), [] if rest != "=en" else "=en")
            if rest != "=en":
                for word in rest.split():
                    skip = re.fullmatch(r"_(\d+)", word)
                    entry.extend(["_"] * int(skip.group(1)) if skip else [word])
    return sections, new


def build(root):
    docroot = os.path.join(root, DOCROOT)
    sections, new = parse_map(os.path.join(root, MAP))
    texts = {loc: {} for loc in LOCALES}  # locale -> key -> (text, source)
    order = []  # keys in first-seen order
    problems = []

    def put(loc, key, text, source):
        if key not in order:
            order.append(key)
        old = texts[loc].get(key)
        if old and old[0] != text:
            problems.append(f"{key} ({loc}): '{old[0]}' at {old[1]} vs '{text}' at {source}")
        elif not old:
            texts[loc][key] = (text, source)

    # Screen titles.
    for loc in LOCALES:
        rel = f"WEB-INF/screendefinitions_{loc}.xml"
        for screen, (line, title) in screen_titles(os.path.join(docroot, rel)).items():
            if screen not in EXCLUDED_SCREENS:
                put(loc, f"{screen}.title", title, f"P/docroot/{rel}:{line}")

    fallback = {SHORT[short]: set(keys) for short, keys in sections.pop("fallback", {}).items()}
    shared_en = {}  # key -> locales that use the shared English JSP
    for jsp, per_locale in sections.items():
        for short, keys in per_locale.items():
            loc = SHORT[short]
            if keys == "=en":
                for k in per_locale["en"]:
                    if k != "_":
                        shared_en.setdefault(k, set()).add(loc)
                continue
            rel = LOCALE_DIR[loc] + jsp
            nodes = text_nodes(os.path.join(docroot, rel))
            if len(nodes) != len(keys):
                listing = "\n".join(f"  {i}: {ln}: {t}" for i, (ln, t) in enumerate(nodes))
                problems.append(f"{rel}: {len(nodes)} nodes but {len(keys)} keys in map.txt\n{listing}")
                continue
            for key, (line, text) in zip(keys, nodes):
                if key != "_":
                    put(loc, key, text, f"P/docroot/{rel}:{line}")
    if problems:
        raise SystemExit("map.txt does not match the legacy files:\n" + "\n".join(problems))
    for loc, keys in fallback.items():
        unknown = sorted(k for k in keys if k not in texts["en_US"])
        if unknown:
            raise SystemExit(f"[fallback] {loc}: keys with no en_US text: {unknown}")
    return texts, order, shared_en, fallback, new


def bundles_and_empties(texts, order, shared_en, fallback):
    """Bundle values per locale (None = no entry) and the empty-key allow-list."""
    values = {loc: {} for loc in LOCALES}
    empties = []
    base = texts["en_US"]
    for key in order:
        if key in base:
            values["en_US"][key] = base[key][0]
        else:
            holders = [f"{loc} {texts[loc][key][1]}" for loc in LOCALES if key in texts[loc]]
            values["en_US"][key] = ""
            empties.append(("en_US", key, "absent in en_US; present in " + ", ".join(holders)))
        for loc in ("ja_JP", "zh_CN"):
            if key in texts[loc]:
                values[loc][key] = texts[loc][key][0]
            elif loc in shared_en.get(key, ()) or key in fallback.get(loc, ()):
                values[loc][key] = None  # falls back to the base text (shared English JSP, or §8 option label)
            elif values["en_US"][key]:
                values[loc][key] = ""
                empties.append((loc, key, f"absent in {loc}; en_US has it at {base[key][1]}"))
            else:
                values[loc][key] = None  # falls back to the empty base value
    return values, empties


def escape(value):
    out = value.replace("\\", "\\\\")
    if out.startswith(" "):
        out = "\\" + out
    return out


def write(path, lines):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=".")
    args = ap.parse_args()
    root = args.root

    texts, order, shared_en, fallback, new = build(root)
    values, empties = bundles_and_empties(texts, order, shared_en, fallback)

    header = [
        "# Generated by scripts/extract_bundles.py from the legacy JSPs and screen definitions (T-BUNDLES).",
        "# Do not edit by hand: change scripts/bundles/map.txt and re-run. UTF-8. Legacy drift is kept (AUD-62).",
        "# An empty value means the element does not exist in this locale (ADR-0003 addendum).",
    ]
    for loc in LOCALES:
        lines = list(header) + [""]
        for key in order:
            v = values[loc][key]
            if v is not None:
                lines.append(f"{key}={escape(v)}")
        if loc == "en_US":
            lines += ["", "# Strings new in this migration (design-spec §8 and §10); base bundle only (OOS-12)."]
            lines += [f"{k}={escape(v)}" for k, v in new]
        write(os.path.join(root, BUNDLE[loc]), lines)

        table = ["key\ttext\tsource"]
        for key in order:
            if key in texts[loc]:
                text, source = texts[loc][key]
            elif loc in shared_en.get(key, ()):
                text, source = texts["en_US"][key]
            else:
                continue
            table.append(f"{key}\t{text}\t{source}")
        write(os.path.join(root, TABLE_DIR, f"{loc}.tsv"), table)

    write(
        os.path.join(root, EMPTY_KEYS),
        ["locale\tkey\tevidence"] + [f"{loc}\t{key}\t{ev}" for loc, key, ev in empties],
    )
    print(f"{len(order)} legacy keys, {len(new)} new keys, {len(empties)} empty values; "
          + ", ".join(f"{loc}: {sum(1 for v in values[loc].values() if v is not None)} entries" for loc in LOCALES))


if __name__ == "__main__":
    sys.exit(main())
