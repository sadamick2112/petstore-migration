# ADR-0025: Placeholder images

- **Status:** Accepted, amended 2026-12-05 (see Addendum)
- **Date:** 2026-12-05
- **Deciders:** project owner (Phase 2 interview)
- **Related:** `petstore-webapp.md` §6 (42 images in `P/docroot/images`), `catalog.md` (`main.jsp` image map; `image`
  columns in `*_details`)

## Context
The legacy app ships 42 GIF images in `P/docroot/images`: category banners and icons, product and item pictures,
logo, separators, the search button, locale flags and the `main.jsp` image map. Seed rows reference images by path.
The legacy code is local only and not in Git because of its license, so **the images cannot be redistributed** or
copied into `app/`.

## Options considered
Images:
1. Original SVG placeholders at the legacy base names with a `.svg` extension. Paths change; tests assert base names.
2. **Original raster placeholders at the exact legacy paths and extensions, generated once and committed (chosen).**
   Full path parity; binary files in Git.
3. One generic placeholder for every picture.

Home image map:
1. **One original SVG with five labeled, linked regions (chosen).**
2. A plain list of five category links.

## Decision
- For every legacy image path, an original placeholder GIF is committed at the **same path and file name**
  (e.g. `images/fish1.gif`, `images/us_flag.gif`). Each one is a plain shape with its file name or label as text and is
  clearly marked as a placeholder. No legacy pixels are copied, traced or derived.
- Placeholders are produced by a small JDK-only generator (`java.awt` / `ImageIO`, no new dependency), run once. The
  output is committed so the build does not depend on it.
- The inventory of paths comes from file names only (directory listing and seed `image` columns). Image contents are
  never opened or reproduced.
- The `main.screen` image map becomes one original SVG with five labeled regions, each linking to the same
  `category.screen?category_id=X` URL as legacy, with accessible text labels.
- Seed image paths are unchanged.

## Consequences
- Contract tests: **parity** for image paths in rendered HTML and seed data. The home screen keeps its five category
  links (**parity** on URLs). The SVG replacing the image map is a visual-only change and needs no deviation test.
- About 42 small binary files are added to Git.

## Addendum (2026-12-05): AI-generated images of the same subjects
**Supersedes** the "plain shape with its file name as text" and "JDK-only generator" parts of the Decision above.
Paths, file names, the SVG home image map and the parity consequences are unchanged.

**Context.** On review the owner first asked to commit the original images, then for AI-generated images "very close
to the originals". `legacy/petstore1.3.1_02/IMAGE_COPYRIGHT` says the graphics "may not be reproduced in any form, in
whole or in part, by any means without prior written authorization of Sun and its licensors". A close imitation would
still reproduce them in part.

**Options offered.** (1) **The owner generates new images with an AI tool from prompts Claude writes (chosen)**;
(2) simple original SVG illustrations rasterized by a JDK-only script; (3) labeled placeholders (the original decision).

**Decision.**
- Each legacy image path gets a new image showing the **same subject**: an animal from the seed data or file name
  (e.g. `fish1.gif` → the fish its seed rows describe), a category banner, a flag, the logo, a separator, the search
  button. Same path, file name, format (GIF) and pixel size.
- The originals are **not** used as a reference: no image-to-image, no tracing, no describing their composition,
  colors or layout in prompts. Prompts take only the subject from the seed text or file name, plus a shared house style.
  Pixel sizes are read from the GIF headers (metadata only).
- Logos and banners use a new "Pet Store" wordmark. No Sun or Java marks.
- Claude writes the prompt list (path, size, subject, style). The owner generates the images with a tool of their
  choice, checks that the tool's terms allow committing the output, and adds the files. Claude checks names, format
  and sizes against the list.
- The images are labeled in `app/` as generated replacements, not the legacy artwork.

**Consequences.**
- The image tool is outside the build and is not a project dependency.
- Image work moves into its own task in `tasks.md`: write the prompt list, the owner generates the images, Claude
  checks them.

## Addendum (2026-12-05): house style and owner-supplied subjects
Raised in T-IMG-PROMPTS. Owner decisions:
- **House style:** a friendly flat vector illustration (simple shapes, clean outlines, a limited flat palette, a
  plain white background, a centered subject). This was chosen over watercolor and photo-realistic styles because it
  reads well at the small sizes and in the 256-color GIF palette. The exact wording is in `docs/image-prompts.md`.
- **Subjects the seed and code do not settle** (14 paths, listed in `docs/image-prompts.md`). The owner may look at
  the legacy image and supply **only the subject's name**. Claude does not open the images, and the list records no
  pose, colors or layout, so the "originals are not a reference" rule above stands.
- `scripts/check_image_prompts.py` checks that the list has exactly the legacy paths and their GIF header sizes. It
  reads file names and the 10-byte header only.
- Not decided here: the seed names `fish1.jpg` (Angelfish), which does not exist among the 42 legacy files. Adding
  an image at that path would be a scope change, so it waits for the owner.

## Addendum (2026-12-05): interim generated placeholders
Owner request. Until the owner's AI-generated images exist, `scripts/make_placeholder_images.py` (Python + Pillow, a
script-only tool) writes an **interim** placeholder GIF at every path in `docs/image-prompts.md`, into
`app/src/main/resources/static/images/`. Each placeholder:
- has the listed pixel size;
- is a flat tile in a per-category color (gray for non-category images);
- shows the list's Subject text and, where there is room, the word "placeholder";
- carries a GIF comment "Generated placeholder, not the legacy artwork".

The legacy images are never opened. The owner's images replace the placeholders file by file. The script never
overwrites a file that lacks its comment. Chosen over making the placeholders final (which would retire the AI-image
step). T-IMG-CHECK still checks the owner's images, and fails while any placeholder remains.

## Addendum (2026-12-05): `images/fish1.jpg` added; correction
**Correction to the "house style and owner-supplied subjects" addendum above.** It treats `fish1.jpg` as a gap
behind a broken image. In fact no legacy screen renders a product image: only `item.jsp:65` renders one, the item's
image, and the Angelfish items use `fish3.gif`. Legacy never requested `fish1.jpg`.

**Context.** The seed names `fish1.jpg` as the Angelfish product's image (`Populate-UTF8.xml:281,286,291`). No such
file exists among the 42 legacy images. The JSON API exposes product images (`ProductView.image`), so a client could
request it and get a 404.

**Options offered.**
1. Leave it as legacy.
2. **Add a new image at `images/fish1.jpg` (chosen by the owner).**
3. Point the seed at an existing image (an FR-12 deviation).

**Decision.**
- A new angelfish image is added at `images/fish1.jpg`: a JPEG (the seed's extension), 120×90 (the pet size), with
  the same house style and rules.
- The seed is unchanged, so FR-12 parity holds.
- It is listed in a separate "Additions (not legacy files)" table in `docs/image-prompts.md`.
- `scripts/check_image_prompts.py` keeps the additions apart:
  - they must be absent from the legacy folder;
  - with `--with-additions`, they must be present in the app's folder.
- `scripts/make_placeholder_images.py` writes an interim JPEG placeholder for it.

## Addendum (2026-12-05): local demo override with the legacy images
**Context.** The owner wants to demo locally with the original images.
- Copying them over the tracked placeholders and git-ignoring the folder would not work: `.gitignore` does not
  affect tracked files, so the next commit could publish the artwork.
- It would also let T-IMG-CHECK pass on the originals.

**Decision** (owner choice: option B, over demoing with the placeholders only).
- A local-only Spring profile `legacy-images` serves `/images/**` from a local folder first, and then from the
  committed placeholders.
- By default that folder is the untracked legacy images folder under `legacy/`; `PETSTORE_LEGACY_IMAGES_DIR`
  overrides it.
- Nothing is copied into `app/`, so the committed images, and what T-IMG-CHECK checks, are unchanged.
- The profile is ignored with `prod`. Startup fails if the folder is missing, and it logs a WARN naming the folder.

**Consequences.**
- The legacy graphics may not be redistributed (`IMAGE_COPYRIGHT`), so this profile is for the owner's private
  local use only. A demo shown to others should use the placeholders or the owner's generated images. That
  judgment is the owner's.
- Tests use a generated 2x2 fixture GIF, never the legacy images.
- Claude never opened the legacy images. The end-to-end run compared only HTTP byte counts with file sizes.

## Addendum (2026-12-05): generated replacement images dropped; placeholders are final
**Owner decision.** Generating new images would take too long. The app relies on:
- the committed, labeled placeholders (`scripts/make_placeholder_images.py`): flat tiles with the subject name and a
  "Generated placeholder, not the legacy artwork" comment;
- the original images, through the local-only `legacy-images` profile (addendum above, README).

This supersedes the "AI-generated images of the same subjects" addendum and the "interim" wording of the
placeholder addendum. The labeling requirement is met by the placeholders' comment and their visible "placeholder"
text.

**Consequences.**
- `docs/image-prompts.md` is kept but marked **not scheduled**. Its paths, sizes and subjects still drive the
  placeholder generator and the check script, and its prompts remain available if images are generated later.
- T-IMG-CHECK is repurposed: it verifies the committed placeholders (every listed path at its format and size, each
  one labeled; `scripts/test_committed_images.py`), so no original artwork can be committed.
- The SVG home map moves to T-CATALOG's acceptance criteria, where `main.screen` is built.
- Contract consequences are unchanged: image paths are parity (FR-12). Rendered pictures are not asserted.

## Addendum (2026-12-05): `legacy-images` only together with `dev`
Raised by the Phase 4 review (question 2). The override was blocked only for `prod`, so any future profile, such as a
staging profile, would have served the original images.

**Owner decision.** `LegacyImagesConfig` is `@Profile("legacy-images & dev & !prod")`: it works only together with
`dev`, and never with `prod`, even when `dev` is also active. Tests cover the following:
- `dev,legacy-images` is active;
- `legacy-images` alone, `test,legacy-images`, `prod,legacy-images` and `dev,prod,legacy-images` are not active.

## Addendum (2026-12-06): the legacy image map with `legacy-images`
**Context.** The home screen always drew the original SVG map. The SVG requests no image, so the `legacy-images`
profile could not show the legacy `splash.gif` there. The owner wants the original map in the private local demo.

**Options offered.**
1. **The template renders the legacy image map only when `legacy-images` is active (chosen by the owner).**
2. Keep the SVG in every profile.

**Decision.**
- When `legacy-images` is active, `main.screen` renders the legacy image map:
  - one `<img src="images/splash.gif" usemap="#petmap" width="350" height="355">`;
  - `<map name="petmap">` with the **six** legacy areas and their `coords`, including the second BIRDS area
    (`P/docroot/main.jsp:44-70`).
- In every other profile the SVG map is unchanged.
- `signon_welcome.screen` includes the same `map` fragment (FR-24), so it switches the same way. The fragment now
  wraps both variants.
- The image comes from the profile's resource handler, so the legacy file is never copied or committed. If the
  folder lacks `splash.gif`, the labeled placeholder is served under the same map.
- Alt text and labels use the existing `main.map.*` messages, the same text the SVG uses.
- The template carries only markup from `main.jsp`: the area coordinates, hrefs and image attributes. That is
  source code, which `LICENSE` §1b lets us redistribute, so the template keeps Sun's copyright notice and
  disclaimer in a parser-level comment.
- How the template knows the profile is active:
  - `shared.internal.LegacyImagesModelAdvice` adds the model attribute `legacyImages = true`.
  - It has the same profile expression as `LegacyImagesConfig`, held in one constant:
    `LegacyImagesConfig.PROFILE = "legacy-images & dev & !prod"`.
  - Without the advice the attribute is absent, and the template draws the SVG.

**Consequences.**
- Contract tests run under `test`, where the advice is absent, so FR-01 is still asserted on the SVG (five
  links). The six-area map appears only in a local-only profile and is not a contract surface.
- Unit tests:
  - the advice is active only under the same profile combinations as `LegacyImagesConfig`;
  - `main.screen` renders the image map with `dev,legacy-images`;
  - `main.screen` renders the SVG without that profile.
