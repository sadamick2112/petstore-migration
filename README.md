# Pet Store Modernization

The Sun/Oracle Java Pet Store 1.3.1_02 **petstore** application (J2EE 1.3, EJB, JSP) migrated to **Java 21, Spring
Boot 3.5 and Spring Modulith**. It is built with Maven and runs locally with no application server.

> **Status:** this README covers running the app locally. It is the starting point for task T-README (`docs/tasks.md`),
> which completes it with the demo walkthrough once all slices are built. Until the slices land, the app starts and
> serves its images, but it has no screens yet: `http://localhost:8080/petstore/` returns 404. Browse and search
> arrive with T-SHARED and T-CATALOG.

## Prerequisites

| Needed for | What |
|---|---|
| Build, test, run | **JDK 21** or newer, on `PATH` or in `JAVA_HOME`. Maven is not needed: use the wrapper `./mvnw`. No Docker, no database server. |
| Original images (optional) | The legacy source in `legacy/`, see [The legacy source](#the-legacy-source-legacy) |
| Image scripts (optional) | Python 3 with Pillow in a local venv, see [Scripts](#scripts) |

## Run locally

From the repository root:

```bash
cd app
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

- The app listens on **http://localhost:8080/petstore/**. For another port, add
  `-Dspring-boot.run.arguments=--server.port=9090`.
- The `dev` profile uses an H2 file database in `app/data/` (git-ignored) and the labeled demo data. Delete
  `app/data/` to start over.
- Stop it with Ctrl+C.

To run the packaged jar instead:

```bash
cd app
./mvnw package -DskipTests
java -jar target/petstore-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev
```

Profiles (`docs/design-spec.md` §11):
- `dev`: local runs;
- `test`: automated tests;
- `prod`: needs `PETSTORE_DB_URL` and `PETSTORE_CARD_KEY` from the environment, never from the repository.

## Using the original images (local only)

By default the app serves **generated placeholder images**, committed in `app/src/main/resources/static/images/`.
The original Pet Store images cannot be redistributed: see `legacy/petstore1.3.1_02/IMAGE_COPYRIGHT` and
`docs/adr/0025-placeholder-images.md`. They are therefore never copied into the app or committed.

For a private local demo, the `legacy-images` profile serves the originals straight from your local `legacy/` folder:

1. Put the legacy source in place, as described in [The legacy source](#the-legacy-source-legacy).
2. Start the app with both profiles, from `app/`:

   ```bash
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,legacy-images
   ```

   or, with the jar: `java -jar target/petstore-0.1.0-SNAPSHOT.jar --spring.profiles.active=dev,legacy-images`.
3. Check the startup log for this line:
   `WARN … LegacyImagesConfig : Profile legacy-images: serving /images/** from …/docroot/images`.

How it behaves:
- **Image folder:** by default `../legacy/petstore1.3.1_02/src/apps/petstore/src/docroot/images`, relative to the
  working directory, which is `app/`. If you start the app from elsewhere, or keep the images somewhere else, set the
  folder explicitly:

  ```bash
  export PETSTORE_LEGACY_IMAGES_DIR=/absolute/path/to/docroot/images
  ```
- **Missing images:** any image the folder does not have falls back to its placeholder. For example,
  `images/fish1.jpg`, which the legacy release never shipped.
- **Missing folder:** if the folder does not exist, the app stops at startup with a message naming the path.
- **Only with `dev`:** the profile does nothing unless `dev` is also active, and never with `prod`.
- **Private use only:** it is for your own machine. For anything shown to others, use the placeholders (the
  default).

## The legacy source (`legacy/`)

`legacy/` holds the original Pet Store 1.3.1_02 source. It is used as read-only evidence for the migration. It is
**not in Git**, because of its license: the whole folder is ignored by the `legacy/` rule in `.gitignore`. To set it up on a fresh clone, unzip the
`petstore1.3.1_02` download into `legacy/`, so that this file exists:

```
legacy/petstore1.3.1_02/src/apps/petstore/src/docroot/images/bird1.gif
```

Then check that the files match the baseline the migration was made from:

```bash
scripts/check-legacy.sh        # expect: "legacy/ unchanged (747 files match the baseline)."
```

You need `legacy/` only for:
- the original images above;
- the scripts that read the legacy source: `scripts/check-legacy.sh`, `scripts/extract_bundles.py`, and
  `scripts/check_image_prompts.py` in its default mode.

Building, testing and running the app do not need it. Never edit anything in `legacy/`.

## Build and test

```bash
cd app
./mvnw verify            # unit, module and integration tests, formatting check (Spotless), coverage report
./mvnw verify -Pe2e      # also the browser journeys (Playwright downloads a browser on first use)
./mvnw spotless:apply    # format the code (Google Java Style)
```

Contract tests for slices that are not built yet are listed in the `contract.pending` property of `app/pom.xml` and
are skipped until their slice lands (ADR-0022).

## Scripts

Python 3 tools under `scripts/`.
- **The image scripts need Pillow.** Install it once in a local, git-ignored venv:

  ```bash
  python3 -m venv .venv && .venv/bin/pip install pillow
  .venv/bin/python3 -m unittest discover -s scripts -v        # the scripts' own tests
  ```
- **The other scripts** run with the system `python3`. Run the scripts' tests with the venv command above.

| Script | What it does |
|---|---|
| `scripts/check-legacy.sh` | Checks that `legacy/` matches its committed checksum baseline. |
| `scripts/equivalence_matrix.py` | Builds `docs/equivalence-matrix.md` from the JUnit reports (after `./mvnw verify`). |
| `scripts/extract_bundles.py` | Regenerates the message bundles and the legacy text tables from `legacy/` (`--check` compares without writing; the locked contract tables are never changed while the tests are locked). |
| `scripts/check_image_prompts.py` | Checks the image list against the legacy image names and sizes (`--images … --with-additions` for the app folder). |
| `scripts/make_placeholder_images.py` | Regenerates the placeholder images (needs Pillow; never overwrites a real image). |
| `scripts/repeat-verify.sh` | Runs the build several times to prove the test results are deterministic. |

## Documentation

| Document | Contents |
|---|---|
| `docs/approach.md` | Strategy, phases and scope |
| `docs/requirements.md` | Functional and non-functional requirements, traced to the legacy source |
| `docs/design-spec.md` | Modules, URLs, flows, API, data model, configuration |
| `docs/technology-guide.md` | Legacy and modern technologies, and what replaces what |
| `docs/tasks.md` | The migration checklist and task status |
| `docs/plan-of-record.md` | A dated log of every change and decision |
| `docs/adr/` | Architectural Decision Records |
| `docs/discovery/` | The inventory and audit of the legacy code |
| `docs/image-prompts.md` | Image paths, sizes and subjects (drives the placeholders); prompts kept, not scheduled |
