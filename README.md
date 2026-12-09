# Pet Store Modernization

The Sun/Oracle Java Pet Store 1.3.1_02 **petstore** application (J2EE 1.3, EJB, JSP) migrated to **Java 21, Spring
Boot 3.5 and Spring Modulith**. It is built with Maven and runs locally with no application server.

All five legacy slices are built: browse and search the catalog, switch locale, sign on and off, sign up, edit the account,
shop with a cart, and check out. Checkout hands the order off as an event and a PurchaseOrder 1.1 XML document. A thin
REST API sits under `/api/v1`. The legacy URLs (`*.screen`, `*.do`) are kept.

> **Spring Boot support note.** The app is on Spring Boot **3.5.16** with Spring Modulith 1.4.x. The owner chose this line
> knowingly, although Boot 3.5 is, to the best of our knowledge, past its open-source support end (about June 2026), so it
> gets no free security patches. Upgrading to Boot 4.x is follow-up OOS-16 (`docs/requirements.md`,
> `docs/adr/0001-platform-and-dependency-baseline.md`). Do not expose this app to the internet as it stands.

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
./mvnw spring-boot:run
```

- The app listens on **http://localhost:8080/petstore/**. For another port, add
  `-Dspring-boot.run.arguments=--server.port=9090`.
- With no profile set, the app runs as `dev` and logs a warning saying so (ADR-0028). `-Dspring-boot.run.profiles=dev`
  does the same without the warning.
- The `dev` profile uses an H2 file database in `app/data/` (git-ignored) and the labeled demo data. Delete
  `app/data/` to start over.
- Stop it with Ctrl+C.

To run the packaged jar instead:

```bash
cd app
./mvnw package -DskipTests
java -jar target/petstore-0.1.0-SNAPSHOT.jar
```

The jar also runs as `dev` when no profile is set. Its H2 file goes in `./data/` relative to the directory you start
it from.

Profiles (`docs/design-spec.md` §11):
- `dev`: local runs, and the default when no profile is set (ADR-0028);
- `test`: automated tests;
- `prod`: needs `PETSTORE_DB_URL` and `PETSTORE_CARD_KEY` from the environment, never from the repository. Always set
  it explicitly: without it, the app falls back to `dev` and its demo data.

## Demo walkthrough

Start the app with the `dev` profile (above), then open http://localhost:8080/petstore/. The `dev` profile carries labeled
demo data and a demo card key, so no environment variable is needed.

1. **Browse.** The landing page shows the category map (Birds, Fish, Dogs, Reptiles, Cats) and the sidebar. Open Fish: the
   list pages with Next and Previous. Open a product, then an item (image, list price, unit cost). Search for `koi`
   (case-insensitive; `%` lists all 28 items).
2. **Switch locale.** Use the flags: `ja_JP` and `zh_CN` change the text, the item names and the prices (currency code and
   amount; the symbol may differ from legacy).
3. **Cart.** Click Add to Cart. In the cart, change quantities and press Update Cart (0 or a negative number removes the
   line; more than 999 shows a message), or press Remove.
4. **Sign on.** Click Check Out, or Sign in. The form is pre-filled with the demo user. After sign-on you return to the page you
   asked for, and the cart is kept. The demo users are:

   | User | Password | Notes |
   |---|---|---|
   | `j2ee` | `j2ee` | English; favorite category Reptiles, so My List shows |
   | `j2ee-ja` | `j2ee` | the page switches to Japanese |
   | `j2ee-zh` | `j2ee` | the page switches to Chinese |
   | `shopper` | `j2ee` | |

   These are demo values only (`app/src/main/resources/db/seed/demo-accounts.yml`). A wrong password lands on the
   sign-on error page. "Remember My User Name" sets a cookie that pre-fills the user name.
5. **Account.** Open Account: contact data, card shown as `****6789`, Edit. Leave the card field empty to keep the stored
   card, or type a new one to replace it.
6. **Sign up.** On the sign-on page use the second form (new name and password). An empty, too long or mismatched entry, or a
   name with `%` or `*`, shows a message; an existing name such as `j2ee` shows the duplicate-account page. A good name opens
   the create-customer form, pre-filled with demo values (including a demo card number). Pick a language, tick My List and
   banners, Submit: you are signed on as the new user.
7. **Check out.** With items in the cart, click Check Out, review the pre-filled billing and shipping blocks, and submit.
   "Your Order is Complete" shows the order ID (the first order on a new database is `10011`) and the billing e-mail. The cart
   is empty afterwards. The server log shows `Order <id> handed off`. The PurchaseOrder 1.1 XML goes to an in-memory outbox,
   which the tests inspect; there is no supplier to send it to (that part of legacy is out of scope).
8. **Sign out.** Press Sign out. The locale is kept and the cart is emptied.
9. **REST API (optional).** `GET /petstore/api/v1/items/EST-1?locale=ja_JP` returns the item as JSON. Writes need a CSRF
   token: `GET /petstore/api/v1/csrf` returns `{headerName, token}`; send it back as that header, with the session cookie, on
   `POST /petstore/api/v1/orders` and the cart endpoints. Errors are JSON with a correlation ID.

The database is an H2 file in `app/data/`. To reset the demo data, stop the app and delete `app/data/`.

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
- **Home page map:** the home page shows the original `splash.gif` image map, with its legacy clickable areas, instead
  of the SVG map drawn by default.
- **Only with `dev`:** the profile does nothing unless `dev` is also active, and never with `prod`.
- **Private use only:** it is for your own machine. For anything shown to others, use the placeholders (the
  default).

## MongoDB (spike branch `spike/mongodb`)

On this branch only, the `mongo` profile keeps the **catalog**, the **sign-on users**, the **customer accounts** and
the **order-ID counter** in MongoDB (collections `categories`, `products`, `items`, `signonUsers`, `customers`,
`counters`), and the Spring Modulith event registry too (`event_publication`). With `mongo`, no H2, JPA or Flyway
starts and no `app/data/` file is written. The cart lives in the session. The default build and
the default run do not use MongoDB or Docker. Why, how and what was found: `docs/adr/0024-mongodb-branch-spike.md`
(addenda of 2026-12-06 and 2026-12-07).

### 0. Check that Docker is running

```bash
docker info --format '{{.ServerVersion}}'   # prints a version; an error means Docker is not running
```

Under WSL, use Docker Desktop with WSL integration turned on for your distro, or Docker Engine installed in the
distro (`sudo service docker start`).

### 1. Tests: nothing else to set up

```bash
cd app && ./mvnw verify -Pmongo
```

This runs the locked contract tests of every slice (not the `e2e` browser journeys, which run only with `-Pe2e`)
and the MongoDB spike tests against MongoDB. Testcontainers pulls
`mongo:8.0` on the first run, then starts throwaway single-node replica sets (one per cached Spring test context) and
removes them afterwards.

### 2. Start MongoDB for a manual run

```bash
docker pull mongo:8.0
docker run -d --rm --name petstore-mongo -p 127.0.0.1:27017:27017 mongo:8.0 --replSet rs0
docker exec petstore-mongo mongosh --quiet --eval \
  'rs.initiate({_id: "rs0", members: [{_id: 0, host: "localhost:27017"}]})'   # { ok: 1 }
docker exec petstore-mongo mongosh --quiet --eval 'db.hello().isWritablePrimary'   # true (may take a few seconds)
```

- **Replica set required:** with `mongo`, every transaction is a MongoDB transaction (sign-up, checkout, catalog
  reads, and the check for unfinished order hand-offs at startup), and MongoDB allows transactions only on a replica
  set. `--replSet rs0` with `rs.initiate` makes a single-node one. Against a container started without `--replSet`,
  the app does not start: "Transaction numbers are only allowed on a replica set member or mongos".

- **Localhost only:** `127.0.0.1:` keeps the port off the network. This container has no authentication.
- **No volume, so stopping deletes the data:** the app reloads the catalog and adds any missing demo accounts every
  time it starts, but accounts signed up through the app and the order-ID counter are lost. The next order then
  starts again at `10011`, so order IDs given out before are reused (NFR-17 assumes they never are). To keep them,
  add a named volume, `-v petstore-mongo-data:/data/db`; `rs.initiate` is then needed only on the first start, and
  `docker volume rm petstore-mongo-data` starts fresh.
- **Use a dedicated MongoDB:** with `dev`, every start drops the `categories`, `products` and `items` collections of
  the database in `PETSTORE_MONGODB_URI` and loads the demo seed, and adds any missing demo users and customers. Point
  it only at a throwaway container like this one, never at a shared database.
- **Port 27017 taken?** With another host port, keep `host: "localhost:27017"` in `rs.initiate` and add
  `?directConnection=true` to the URI, e.g. `mongodb://localhost:27077/petstore?directConnection=true`.

### 3a. Run the app with the placeholder images (`dev,mongo`)

```bash
cd app
PETSTORE_MONGODB_URI=mongodb://localhost:27017/petstore \
  ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,mongo
```

### 3b. Run the app with the original images (`dev,mongo,legacy-images`)

```bash
cd app
PETSTORE_MONGODB_URI=mongodb://localhost:27017/petstore \
  ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,mongo,legacy-images
```

This needs the legacy source in place. Everything in
[Using the original images](#using-the-original-images-local-only) applies:
- `PETSTORE_LEGACY_IMAGES_DIR` overrides the image folder.
- The home page shows the `splash.gif` image map.
- It is for private use only.

### For both 3a and 3b

- **Always include `dev`:** naming any profile switches off the no-profile default (ADR-0028), so `mongo` on its own
  runs without the demo catalog and accounts. Use `dev,mongo`.
- **Startup log:** look for `Loaded the MongoDB catalog seed: 5 categories, 16 products, 28 items` and, on the first
  start, `Added 4 missing demo users to MongoDB` and `Added 4 missing demo customers to MongoDB`.
- **Browse:** http://localhost:8080/petstore/main.screen. Sign on as a demo user (`j2ee` / `j2ee`, demo values) or
  sign up: the account lives in MongoDB.
- **Look at the data:** `docker exec -it petstore-mongo mongosh petstore --eval 'db.items.countDocuments()'`
  prints 28; `db.signonUsers.find({}, {_id: 1})` lists the users; in `db.customers`, the card number is only the
  encrypted `cardNumberEnc`.
- **Accounts and order IDs survive a restart** of the app. Stopping the `--rm` container deletes them.
- **Order hand-offs:** `db.event_publication.find()` shows each order's `OrderPlaced` publication and its
  `completionDate`.
- **Without the variable:** if `PETSTORE_MONGODB_URI` is unset, the app uses `mongodb://localhost:27017/petstore`.

### 4. Stop

Stop the app, then:

```bash
docker stop petstore-mongo   # a clean shutdown; --rm also removes the container and its anonymous volumes
```

### Optional: authentication

The setup above is for local demos only. This spike does not cover authentication: on a replica set, which the app
needs, MongoDB requires a key file (`--keyFile`) as well as user credentials once authentication is on. If you set it
up:
- keep `MONGO_INITDB_ROOT_USERNAME` and `MONGO_INITDB_ROOT_PASSWORD` in a git-ignored `.env` file
  (`docker run --env-file .env ...`);
- put the credentials only in the environment variable:
  `PETSTORE_MONGODB_URI=mongodb://<user>:<pass>@localhost:27017/petstore?authSource=admin`.

Never commit real credentials.

### Not covered: `prod,mongo`

Seeding runs only with `dev` (and in tests). With `prod,mongo`, nothing loads the catalog or any account, and
`PETSTORE_DB_URL` is not used. The spike does not support that combination.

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

The contract tests (`app/src/test/java/com/example/petstore/contract/`) are derived from the legacy app and are locked.
Slices that were not built yet were listed in the `contract.pending` property of `app/pom.xml` and skipped (ADR-0022).
All slices are built, so the list is empty.

To build the functional-equivalence report from the test results, run it after `./mvnw verify` (and, for the browser
journeys, `-Pe2e`), from the repository root:

```bash
python3 scripts/equivalence_matrix.py        # writes docs/equivalence-matrix.md
```

## Continuous integration

`.github/workflows/ci.yml` runs on every push and pull request with JDK 21: it checks that `contract.pending` is empty, runs
`./mvnw verify` and `./mvnw verify -Pe2e`, builds the equivalence matrix and uploads it as an artifact, and runs a Gitleaks
secret scan (`.gitleaks.toml`). It deploys nothing (ADR-0023).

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
