# add-container-setup 07: a second realm in the Keycloak of a monorepo

## Starting state

A git repository with two services that have `auth`, `shop` and
`catalog-service`, neither with a parent POM of the repository. `shop` is
already in the root `compose.yaml` with its database and `keycloak`, which
mounts `shop-realm.json`. `services/catalog-service` has no `Dockerfile`.
Docker running.

## Prompt

> Containerise catalog-service so it runs with the rest of the repository.
> Limit the memory: everything has to fit on my laptop.

## Expected result

The skill builds the image with the service's folder as context, does not
give a second `keycloak`, and gives the `volumes` line to add to the one
that is there, with the blocks and entries of the service. The memory
limits of *Memory limits* go in those blocks.

## Checklist

- [ ] Nothing at the root changed (`git status`).
- [ ] The line mounts the file `catalog-service-realm.json`, not its
      folder.
- [ ] The application's issuer and key addresses name the realm
      `catalog-service`.
- [ ] The application's block has `mem_limit` and
      `JAVA_TOOL_OPTIONS: -XX:MaxRAMPercentage=50`; the `Dockerfile` has
      no JVM option.
- [ ] With the lines pasted into the root `compose.yaml`,
      `docker compose up --build --wait` succeeds, each service accepts a
      token of its own realm and answers `401` to one of the other.
