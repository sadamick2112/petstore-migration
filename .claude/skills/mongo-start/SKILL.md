---
name: mongo-start
description: Start the PetStore MongoDB container (petstore-mongo, mongo:8.0) for the dev,mongo profile on the spike/mongodb branch, initialize its single-node replica set rs0, and confirm it is a writable primary. Use when the user wants to run the app against MongoDB or asks to start PetStore Mongo. Safe to run again; it never starts a second container.
allowed-tools: Bash(docker *)
---

# Start PetStore MongoDB

Wraps README "MongoDB → 2. Start MongoDB for a manual run". The data is throw-away: `--rm` and no volume, so stopping
the container deletes it. Do not start the app; only report how to.

Run each step and stop at the first failure, showing the command output.

## 1. Docker is reachable

```bash
docker info --format '{{.ServerVersion}}'
```

If this fails, stop and tell the user: under WSL, turn on Docker Desktop's WSL integration for this distro, or start
Docker Engine in the distro with `sudo service docker start`.

## 2. Already running?

```bash
docker ps --filter 'name=^petstore-mongo$' --format '{{.Names}} {{.Status}}'
```

If it prints a line, skip to step 4 (initialize only if needed). Never start a second container.

If `docker ps -a` shows a stopped `petstore-mongo` (not expected with `--rm`), report it and ask before removing it.

## 3. Start the container

Pull the image only if it is missing:

```bash
docker image inspect mongo:8.0 >/dev/null 2>&1 || docker pull mongo:8.0
docker run -d --rm --name petstore-mongo -p 127.0.0.1:27017:27017 mongo:8.0 --replSet rs0
```

If `docker run` fails because port 27017 is taken, stop. Report what holds the port
(`docker ps --filter publish=27017`) and point to the README note "Port 27017 taken?". Do not pick another port on your
own.

## 4. Initialize the replica set (only if needed)

Wait for mongod to answer (poll every 2 s, up to 30 s):

```bash
for i in $(seq 1 15); do
  docker exec petstore-mongo mongosh --quiet --eval 'db.runCommand({ping: 1}).ok' 2>/dev/null | grep -q 1 && break
  sleep 2
done
```

Then initialize, which is a no-op if `rs0` already exists. It must print `1`:

```bash
docker exec petstore-mongo mongosh --quiet --eval \
  'try { rs.status().ok } catch (e) { rs.initiate({_id: "rs0", members: [{_id: 0, host: "localhost:27017"}]}).ok }'
```

Keep `host: "localhost:27017"` as written: it is the address the app connects to.

## 5. Confirm it is ready

Poll until it is a writable primary (every 2 s, up to 30 s):

```bash
for i in $(seq 1 15); do
  r=$(docker exec petstore-mongo mongosh --quiet --eval 'db.hello().isWritablePrimary' 2>/dev/null)
  [ "$r" = "true" ] && echo "isWritablePrimary: true" && break
  sleep 2
done
docker exec petstore-mongo mongosh --quiet --eval 'rs.status().set'   # rs0
```

If it never prints `true`, report a timeout and show `docker logs --tail 30 petstore-mongo`.

## 6. Report

Tell the user, briefly:
- `petstore-mongo` is running, replica set `rs0`, writable primary: **ready** (say "already running" if step 2 found it).
- URI: `mongodb://localhost:27017/petstore` (localhost only, no authentication).
- Run the app from the repository root:
  ```bash
  cd app
  PETSTORE_MONGODB_URI=mongodb://localhost:27017/petstore \
    ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev,mongo
  ```
  Always include `dev` (ADR-0028); add `legacy-images` for the original images if `legacy/` is in place.
- The data is throw-away: `/mongo-stop` deletes the sign-ups and the order-ID counter.
