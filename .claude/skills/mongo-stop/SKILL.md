---
name: mongo-stop
description: Shut down the PetStore MongoDB container (petstore-mongo) started by /mongo-start. Stopping deletes all its data (container started with --rm and no volume).
disable-model-invocation: true
allowed-tools: Bash(docker *)
---

# Stop PetStore MongoDB

Wraps README "MongoDB → 4. Stop". Run each step and stop at the first failure, showing the command output.

## 1. Docker is reachable

```bash
docker info --format '{{.ServerVersion}}'
```

If this fails, stop and tell the user: under WSL, turn on Docker Desktop's WSL integration for this distro, or start
Docker Engine in the distro with `sudo service docker start`.

## 2. Is it running?

```bash
docker ps --filter 'name=^petstore-mongo$' --format '{{.Names}} {{.Status}}'
```

If nothing prints, tell the user `petstore-mongo` is not running and stop.

## 3. Stop it

Say first that this deletes the data: accounts signed up through the app and the order-ID counter (the next order
starts again at `10011`). Then:

```bash
docker stop petstore-mongo   # clean shutdown; --rm removes the container and its anonymous volume
```

## 4. Confirm it is gone

```bash
docker ps -a --filter 'name=^petstore-mongo$' --format '{{.Names}}'
```

It must print nothing. If it still lists the container, report that and show `docker ps -a --filter name=petstore-mongo`.

## 5. Report

- `petstore-mongo` is stopped and removed; its data is gone.
- If a `dev,mongo` app is still running, stop it too (Ctrl+C); without the database it only logs connection errors.
- `/mongo-start` gives a fresh database next time.
