# Image prompts — new same-subject images for the 42 legacy image paths

> **Status: not scheduled (owner decision 2026-12-05, ADR-0025 addendum).** The owner dropped generating new
> images. The app uses the generated placeholders (`scripts/make_placeholder_images.py`), and the originals only
> locally, through the `legacy-images` profile (README). This file is kept: its paths, sizes and subjects drive the
> placeholder generator and `scripts/check_image_prompts.py`. The prompts remain available if images are generated
> later.

Task T-IMG-PROMPTS, per the ADR-0025 addendum. The owner generates each image with an AI tool of their choice from
the prompt below, checks that the tool's terms allow committing the output, and adds the file under
`app/src/main/resources/static/images/` with the same file name. T-IMG-CHECK then checks the names, format and sizes.

**Rules (ADR-0025):**
- Each image shows the **same subject** as the legacy path, taken from the seed text, the code that uses the image,
  or the file name.
- The original images are not a reference. Do not use image-to-image, tracing or "in the style of" prompts. This
  list does not describe the originals' composition, colors or layout.
- Logos and banners use a new **"Pet Store"** wordmark. No Sun or Java names or marks.
- The pixel sizes were read from the legacy GIF headers (metadata only).
- `python3 scripts/check_image_prompts.py` checks that the list below has exactly the 42 legacy paths, with those
  sizes.

## House style (prepend to every prompt)

> Friendly flat vector illustration. Simple shapes, clean dark outlines, a limited bright palette (at most about 16
> flat colors, no gradients, no photographic texture). Plain white background. The subject is centered and fills
> most of the frame, with a small even margin. No text unless the prompt asks for it. No shadows, frames or borders.

Owner decision, 2026-12-05 (ADR-0025 addendum): this style reads well at 120×90 and survives the 256-color GIF
palette.

**Producing the file:**
1. Generate at a larger size with the same aspect ratio.
2. Downscale to the exact pixel size in the table.
3. Save as GIF (GIF89a), with the background left white (not transparent).

`separator.gif` (1×18) is too small for an AI tool. Draw it directly as a 1-pixel-wide, 18-pixel-high vertical line
in mid-gray (#999999).

## Prompt list

Subject sources:
- `seed` = `P/docroot/populate/Populate-UTF8.xml`, en_US rows;
- `code` = the JSP or Java file that renders the image;
- `owner` = a subject name the owner supplied (2026-12-05), with no other detail (see the next section).

| Path | Size (px) | Subject | Subject source | Prompt (after the house style) |
|---|---|---|---|---|
| `images/banner_birds.gif` | 298x60 | Birds category banner | code: `BannerHelper.java:68` (advice banner for favourite category BIRDS) | A wide horizontal banner: two or three cheerful birds on the left, the text "Pet Store" on the right. |
| `images/banner_cats.gif` | 298x60 | Cats category banner | code: `BannerHelper.java:64` | A wide horizontal banner: a cat on the left, the text "Pet Store" on the right. |
| `images/banner_dogs.gif` | 298x60 | Dogs category banner | code: `BannerHelper.java:62,72` | A wide horizontal banner: a dog on the left, the text "Pet Store" on the right. |
| `images/banner_fish.gif` | 298x60 | Fish category banner | code: `BannerHelper.java:70` | A wide horizontal banner: two tropical fish on the left, the text "Pet Store" on the right. |
| `images/banner_logo.gif` | 377x72 | Store logo in the page banner | code: `P/docroot/banner.jsp:52` (logo linking to `main.screen`) | A wide wordmark logo: the text "Pet Store" in a rounded friendly typeface with a small paw-print mark before it. |
| `images/banner_reptiles.gif` | 298x60 | Reptiles category banner | code: `BannerHelper.java:66` | A wide horizontal banner: a lizard on the left, the text "Pet Store" on the right. |
| `images/bird1.gif` | 120x90 | Finch | seed: product AV-SB-02 "Finch", item EST-19 (adult male) | An adult male finch perched on a short branch. |
| `images/bird2.gif` | 120x90 | Finch | owner | A finch perched on a short branch. |
| `images/bird3.gif` | 120x90 | Parrot | owner | A parrot perched on a short branch. |
| `images/bird4.gif` | 120x90 | Amazon parrot | seed: product AV-CB-01 "Amazon Parrot", item EST-18 | An Amazon parrot perched on a short branch. |
| `images/bird5.gif` | 120x90 | Parrot | owner | A parrot perched on a short branch. |
| `images/bird6.gif` | 120x90 | Dove | owner | A dove perched on a short branch. |
| `images/birds_icon.gif` | 74x74 | Birds category | seed: category BIRDS image | A square icon of a single bird. |
| `images/cat1.gif` | 120x90 | Persian cat | seed: product FL-DLH-02 "Persian", items EST-16, EST-17 | A long-haired Persian cat sitting. |
| `images/cat2.gif` | 120x90 | Tiger | owner | A tiger sitting. |
| `images/cat3.gif` | 120x90 | Manx cat | seed: product FL-DSH-01 "Manx", items EST-14, EST-15 | A Manx cat sitting. |
| `images/cat4.gif` | 120x90 | Cat | owner | A pet cat sitting. |
| `images/cats_icon.gif` | 78x80 | Cats category | seed: category CATS image | A square icon of a single cat's head. |
| `images/dog1.gif` | 120x90 | Golden Retriever | seed: product K9-RT-01 "Golden Retriever", item EST-28 | A Golden Retriever sitting. |
| `images/dog2.gif` | 120x90 | Bulldog | seed: product K9-BD-01 "Bulldog", items EST-6, EST-7 | A Bulldog sitting. |
| `images/dog3.gif` | 120x90 | Terrier | owner | A terrier sitting. |
| `images/dog4.gif` | 120x90 | Chihuahua | seed: product K9-CW-01 "Chihuahua", items EST-26, EST-27 | A Chihuahua sitting. |
| `images/dog5.gif` | 120x90 | Labrador Retriever | seed: product K9-RT-02 "Labrador Retriever"; also used by K9-DL-01 "Dalmation" (owner chose the Labrador) | A Labrador Retriever sitting. |
| `images/dog6.gif` | 120x90 | Poodle | seed: product K9-PO-02 "Poodle", item EST-8 | A Poodle sitting. |
| `images/dogs_icon.gif` | 83x81 | Dogs category | seed: category DOGS image | A square icon of a single dog's head. |
| `images/fish2.gif` | 120x90 | Goldfish | seed: product FI-FW-02 "Goldfish", items EST-20, EST-21 | A goldfish swimming, seen from the side. |
| `images/fish3.gif` | 120x90 | Koi | seed: product FI-FW-01 "Koi"; items EST-1, EST-2, EST-4, EST-5 ("Fresh Water fish from Japan") | A koi swimming, seen from the side. |
| `images/fish4.gif` | 120x90 | Tiger shark | seed: product FI-SW-02 "Tiger Shark", item EST-3 | A tiger shark swimming, seen from the side. |
| `images/fish_icon.gif` | 78x81 | Fish category | seed: category FISH image | A square icon of a single fish. |
| `images/frog1.gif` | 120x90 | Tree frog | owner | A tree frog sitting on a leaf. |
| `images/ja_flag.gif` | 22x15 | Flag of Japan | code: `P/docroot/banner.jsp:92` (link to `changelocale.do?locale=ja_JP`) | The flag of Japan, flat, filling the whole frame, no margin. |
| `images/jrat1.gif` | 120x90 | Rat | owner | A pet rat sitting. |
| `images/lizard1.gif` | 120x90 | Lizard | owner | A lizard on a flat rock. |
| `images/lizard2.gif` | 120x90 | Iguana | seed: product RP-LI-02 "Iguana", item EST-13 ("Friendly green friend") | A green iguana on a flat rock. |
| `images/lizard3.gif` | 120x90 | Rattlesnake | seed: product RP-SN-01 "Rattlesnake", items EST-11, EST-12 (the seed text, not the file name, gives the subject) | A coiled rattlesnake with its tail raised. |
| `images/logo-topbar.gif` | 287x59 | Store logo for a top bar | owner (confirmed) | A wide wordmark logo: the text "Pet Store" in a rounded friendly typeface with a small paw-print mark before it. |
| `images/reptiles_icon.gif` | 79x79 | Reptiles category | seed: category REPTILES image | A square icon of a single lizard. |
| `images/search.gif` | 42x18 | Magnifying-glass search icon | owner | A small magnifying-glass icon, no text. |
| `images/separator.gif` | 1x18 | Separator | owner (confirmed) | Draw directly: a 1-pixel vertical line in mid-gray (#999999). |
| `images/splash.gif` | 357x347 | Pet selection map of the five categories | code: `P/docroot/main.jsp:45-65` (image-map areas "Birds", "Fish", "Dogs", "Reptiles", "Cats"; alt "Pet Selection Map") | A pet selection map: five clearly separated areas, each with one animal and its label: "Birds", "Fish", "Dogs", "Reptiles", "Cats". |
| `images/us_flag.gif` | 22x15 | Flag of the United States | code: `P/docroot/banner.jsp:81` (link to `changelocale.do?locale=en_US`) | The flag of the United States, flat, filling the whole frame, no margin. |
| `images/zh_flag.gif` | 22x15 | Flag of the People's Republic of China | code: `P/docroot/banner.jsp:103` (link to `changelocale.do?locale=zh_CN`) | The flag of the People's Republic of China, flat, filling the whole frame, no margin. |

`splash.gif` stays at its path for path parity. `main.screen` itself shows the new SVG map (ADR-0025; built in
T-CATALOG). With the local-only `legacy-images` profile it shows the legacy image map over `splash.gif` instead
(ADR-0025 addendum 2026-12-06; T-IMG-MAP-LOCAL).

## Additions (not legacy files)

The seed names these paths, but legacy never shipped a file for them. Owner decision, 2026-12-05 (ADR-0025
addendum): they get new images too, under the same rules and house style. `check_image_prompts.py` keeps them
apart: they must be absent from the legacy folder, and with `--with-additions` they must be present in the app's
folder.

| Path | Size (px) | Subject | Subject source | Prompt (after the house style) |
|---|---|---|---|---|
| `images/fish1.jpg` | 120x90 | Angelfish | seed: product FI-SW-01 "Angelfish" ("Salt Water fish from Australia"), product image in all three locales (`Populate-UTF8.xml:281,286,291`) | An angelfish swimming, seen from the side. |

Produce this one as a **JPEG** (the seed names `.jpg`), at the 120×90 pet size, with a white background.

## Owner-supplied subjects

For these 14 paths the seed data and the code do not settle the subject. The owner looked at the legacy images and
supplied **only the subject's name** (2026-12-05). Colors were dropped at the owner's choice, because ADR-0025 keeps
the original's look out of the prompts. Two changes the owner proposed to seed-settled images (`bird1.gif` to a
parakeet, `lizard3.gif` to a gecko) were withdrawn, so those images match their seed products.

| Path | Provisional subject | Owner's subject |
|---|---|---|
| `images/bird2.gif` | a bird | finch |
| `images/bird3.gif` | a bird | parrot |
| `images/bird5.gif` | a bird | parrot |
| `images/bird6.gif` | a bird | dove |
| `images/cat2.gif` | a cat | tiger |
| `images/cat4.gif` | a cat | cat |
| `images/dog3.gif` | a dog | terrier |
| `images/dog5.gif` | Dalmatian (the seed also uses it for Labrador Retriever) | Labrador Retriever (the Dalmation product page shows it too) |
| `images/frog1.gif` | a frog | tree frog |
| `images/jrat1.gif` | a rat | rat |
| `images/lizard1.gif` | a lizard | lizard |
| `images/logo-topbar.gif` | "Pet Store" wordmark logo | confirmed |
| `images/search.gif` | "Search" button | magnifying-glass icon (no text) |
| `images/separator.gif` | 1-pixel vertical line | confirmed |

## Note on `fish1.jpg`

The seed names `fish1.jpg` as the Angelfish product's image (`Populate-UTF8.xml:281,286,291`), but no such file exists
among the 42 legacy files. No legacy screen shows a product image: only `item.jsp:65` renders one, the item's image,
and the Angelfish items use `fish3.gif`. So legacy never showed a broken image. A product image can still reach a
client through the JSON API (`ProductView.image`), so the owner chose to add `images/fish1.jpg` (above).
