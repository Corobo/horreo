# GitHub Actions for Java projects

One workflow, `.github/workflows/ci.yml`, with a build job and, when the
project has a `Dockerfile`, an image job; and `.github/dependabot.yml`.
Action versions come from the GitHub Actions table in
[java/versions.md](java/versions.md).

Run on GitHub, from temporary projects: the workflow of section 1 and
the one of section 4 for a child of a parent POM without a wrapper of
its own, both with the image job that does not publish. The build, the
tests and the image passed; a push that only changed the README started
nothing, and one that changed Markdown under `src/`, or a contract
outside the project, did. **Not built yet:** the image job that
publishes, the workflow of section 4 for a project that inherits from
`spring-boot-starter-parent`, and `paths` on a pull request, which uses
the same patterns. Dependabot has not run with these files.

## 1. Workflow

Create `.github/workflows/ci.yml`. `<main branch>` and `<image>` are the
user's answers. The `image` job below publishes; when the user does not
want that, use the one of *An image that is not published*.

```yaml
name: ci

on:
  push:
    branches: [<main branch>]
    paths:
      - "**"
      - "!**/*.md"
      - src/**
  pull_request:
    paths:
      - "**"
      - "!**/*.md"
      - src/**

concurrency:
  group: ci-${{ github.ref }}
  cancel-in-progress: true

permissions:
  contents: read

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: 25
          cache: maven
      - name: Build and test
        run: ./mvnw -B verify

  image:
    needs: build
    runs-on: ubuntu-latest
    permissions:
      contents: read
      packages: write
    steps:
      - uses: actions/checkout@v7
      - uses: docker/setup-buildx-action@v4
      - uses: docker/login-action@v4
        if: github.event_name == 'push'
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}
      - id: meta
        uses: docker/metadata-action@v6
        with:
          images: <image>
          tags: |
            type=sha
            type=ref,event=branch
      - uses: docker/build-push-action@v7
        with:
          context: .
          push: ${{ github.event_name == 'push' }}
          tags: ${{ steps.meta.outputs.tags }}
          labels: ${{ steps.meta.outputs.labels }}
          cache-from: type=gha
          cache-to: type=gha,mode=max
```

Without a `Dockerfile`, leave the `image` job out.

- `paths` keeps a change that only touches Markdown from running it. The
  last pattern that matches a file decides, so `src/**` brings back the
  Markdown the application packages. A workflow skipped this way leaves
  its checks *Pending*: if the user makes them required in the branch's
  rules, a pull request with only documentation cannot be merged. Say so,
  and leave `paths` out if they need that.
- `java-version` is `stack.java` from the manifest.
- `cache: maven` keys the cache on `pom.xml`, so dependencies are
  downloaded again only when it changes.
- `ubuntu-latest` has Docker, so the Testcontainers tests run as they do
  locally. A failing test fails the job; do not add `-DskipTests` or
  `continue-on-error`.
- `concurrency` cancels a run when a newer commit of the same branch
  arrives.
- The image job runs only after the tests pass. Pull requests build the
  image without logging in or pushing; pushes to the main branch publish
  it tagged with the short commit SHA and the branch name.
- `cache-from` and `cache-to` keep the image layers in the Actions cache
  between runs. The `Dockerfile`'s own cache mount does not survive
  between runners; the layer cache does.
- The package is created private on its first push. Making it public, or
  linking it to the repository, is done in the package settings on
  GitHub.

### An image that is not published

It proves on every run that the image builds, and needs no permission
beyond reading. In place of the `image` job above:

```yaml
  # The image is built and not published.
  image:
    needs: build
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
      - uses: docker/setup-buildx-action@v4
      - uses: docker/build-push-action@v7
        with:
          context: .
          outputs: type=cacheonly
          cache-from: type=gha
          cache-to: type=gha,mode=max
```

`outputs: type=cacheonly` says that the result only feeds the layer
cache. With `push: false` instead, the job works but logs a warning that
no output was specified.

## 2. Dependabot

Create `.github/dependabot.yml`:

```yaml
version: 2
updates:
  # Ignored below: the versions horreo pins and verifies together. Change them on purpose, not one by one.
  - package-ecosystem: maven
    directory: /
    schedule:
      interval: weekly
    ignore:
      - dependency-name: "org.springframework.boot:*"
        update-types: ["version-update:semver-major", "version-update:semver-minor", "version-update:semver-patch"]
      - dependency-name: "org.apache.maven:apache-maven"
        update-types: ["version-update:semver-major", "version-update:semver-minor", "version-update:semver-patch"]
      - dependency-name: "org.apache.maven.wrapper:maven-wrapper"
        update-types: ["version-update:semver-major", "version-update:semver-minor", "version-update:semver-patch"]
      - dependency-name: "com.tngtech.archunit:*"
        update-types: ["version-update:semver-major", "version-update:semver-minor", "version-update:semver-patch"]
      - dependency-name: "org.openapitools:openapi-generator-maven-plugin"
        update-types: ["version-update:semver-major", "version-update:semver-minor", "version-update:semver-patch"]
      - dependency-name: "net.javacrumbs.shedlock:*"
        update-types: ["version-update:semver-major", "version-update:semver-minor", "version-update:semver-patch"]
      - dependency-name: "org.springframework.modulith:*"
        update-types: ["version-update:semver-major", "version-update:semver-minor", "version-update:semver-patch"]
  - package-ecosystem: github-actions
    directory: /
    schedule:
      interval: weekly
  - package-ecosystem: docker
    directory: /
    schedule:
      interval: weekly
    ignore:
      - dependency-name: eclipse-temurin
  - package-ecosystem: docker-compose
    directory: /
    schedule:
      interval: weekly
    ignore:
      - dependency-name: postgres
      - dependency-name: apache/kafka
      - dependency-name: rabbitmq
      - dependency-name: keycloak/keycloak
      - dependency-name: otel/opentelemetry-collector-contrib
```

Keep only the ecosystems the project has: `docker` with a `Dockerfile`,
`docker-compose` with a `compose.yaml`. Dependabot does not see the image
tags written in Java test code (Testcontainers); those change by hand,
with the ones of `compose.yaml`.

**What it leaves alone.** The versions of
[java/versions.md](java/versions.md), except the actions, are the ones
the skills write and were verified together; one the project chose
itself (`[versions]`) is its user's to change. One proposed alone can
break what the others expect: a new major of `eclipse-temurin` changes the Java of the image
and not the one of `pom.xml`, and a new tag in `compose.yaml` leaves the
tests on the old one. Write each `ignore` whole: a component the project
does not have costs nothing there, and an add-on may bring it later.

- The Maven entries list the three `update-types` instead of only the
  name. That form stops only the weekly version updates; an entry with
  only a name also stops the security updates of that dependency, where the
  repository has them on. `apache-maven` and `maven-wrapper` are what
  `.mvn/wrapper/maven-wrapper.properties` pins.
- The images have only the name: Dependabot has no security updates for
  them. A fix in the JRE or in Alpine therefore comes with the versions
  table, or by hand.
- If the user wants Dependabot to propose those versions too, leave the
  `ignore` lists out, except for the image of the `Dockerfile`, whose
  Java is the manifest's:

  ```yaml
    ignore:
      - dependency-name: eclipse-temurin
        update-types: ["version-update:semver-major"]
  ```

## 3. Verify

Run what the build job runs:

```bash
./mvnw -B verify
```

With a `Dockerfile`, run what the image job builds. Tag the image with
a name of its own and a timestamp, so it cannot replace an image of
another project on the same machine, and remove exactly that tag
afterwards:

```bash
tag="horreo-verify/<project>:$(date +%Y%m%d%H%M%S)"
docker build -t "$tag" .
docker image rm "$tag"
```

Then tell the user that the workflow runs on their next push or pull
request and, when the image is published, that the first push to the main
branch creates the package in GitHub Container Registry.

## 4. Inside a larger repository

The project is one of several in its git repository (*A project inside
a larger repository* in [conventions.md](conventions.md)). Write
nothing. Give, after the summary, a workflow of the project's own for
the repository root, and the Dependabot entries for its folder.

`<path>` is the project folder relative to the repository root
(`git rev-parse --show-prefix` in the project root, without the
trailing `/`). Read the `<parent>` of `pom.xml` and the wrapper the
project uses (*Inside a larger repository* in
[java/versions.md](java/versions.md)):

| | `pom.xml` inherits from `spring-boot-starter-parent` | `pom.xml` inherits from a parent POM in the repository |
|---|---|---|
| `<build command>` | `./mvnw -B verify` | the same, with the wrapper the project uses (`../../mvnw -B verify` when it has none of its own) |
| Root files in `paths` | none | the parent `pom.xml`; `mvnw` and `.mvn/**` too when the project has no wrapper of its own |
| Contracts in `paths` | the ones the project publishes or reads | the same |
| Root files in `cache-dependency-path` | none | the parent `pom.xml` |
| Image `context` | `<path>` | `.` |

A workflow of its own, rather than a job in a shared one, because the
`paths` filter that keeps the build of one project from running on every
change of another belongs to a workflow, and its name and concurrency
group keep it apart from the others'. It goes at
`.github/workflows/<project>.yml` in the repository root. For a project
whose `pom.xml` inherits from a parent POM at the root and that has no
wrapper of its own:

```yaml
name: <project>

on:
  push:
    branches: [<main branch>]
    paths:
      - <path>/**
      - "!<path>/**/*.md"
      - <path>/src/**
      - <contract>
      - pom.xml
      - mvnw
      - .mvn/**
      - .github/workflows/<project>.yml
  pull_request:
    paths:
      - <path>/**
      - "!<path>/**/*.md"
      - <path>/src/**
      - <contract>
      - pom.xml
      - mvnw
      - .mvn/**
      - .github/workflows/<project>.yml

concurrency:
  group: <project>-${{ github.ref }}
  cancel-in-progress: true

permissions:
  contents: read

jobs:
  build:
    runs-on: ubuntu-latest
    defaults:
      run:
        working-directory: <path>
    steps:
      - uses: actions/checkout@v7
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: 25
          cache: maven
          cache-dependency-path: |
            pom.xml
            <path>/pom.xml
      - name: Build and test
        run: ../../mvnw -B verify

  image:
    needs: build
    runs-on: ubuntu-latest
    permissions:
      contents: read
      packages: write
    steps:
      - uses: actions/checkout@v7
      - uses: docker/setup-buildx-action@v4
      - uses: docker/login-action@v4
        if: github.event_name == 'push'
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}
      - id: meta
        uses: docker/metadata-action@v6
        with:
          images: <image>
          tags: |
            type=sha
            type=ref,event=branch
      - uses: docker/build-push-action@v7
        with:
          context: .
          file: <path>/Dockerfile
          push: ${{ github.event_name == 'push' }}
          tags: ${{ steps.meta.outputs.tags }}
          labels: ${{ steps.meta.outputs.labels }}
          cache-from: type=gha,scope=<project>
          cache-to: type=gha,mode=max,scope=<project>
```

- `../../mvnw` is the way from `<path>` to the root's wrapper; use the
  project's own `./mvnw` when it has one (and leave `mvnw` and
  `.mvn/**` out of `paths`), and the right number of `../` for its
  depth.
- For a project that inherits from `spring-boot-starter-parent`, leave
  the root files out of `paths` and `cache-dependency-path`, run
  `./mvnw -B verify`, and set `context: <path>`.
- The three `<path>` patterns go in that order: the last one that matches
  a file decides, so Markdown does not build the project, except the
  Markdown it packages from `src/`.
- `<contract>` is one line per file kept outside the project that it
  publishes or reads, for example `contracts/events/orders.yaml`. Look at
  the root for a folder of AsyncAPI or OpenAPI documents, take the ones
  that name this project or the services it consumes from, and confirm
  the list; say that a service it starts reading later needs its line.
  With none, leave the line out.
- `cache-dependency-path` keys the Maven cache on every POM the build
  reads, so a version changed in the parent downloads again.
- The `scope` of the layer cache keeps each project's image layers
  apart in the Actions cache.
- When the image is not published, use the job of *An image that is not
  published* in section 1 with `file: <path>/Dockerfile`, the `context`
  of the table above (`.` or `<path>`) and the cache `scope` of the
  listing.
- Every pull request that does not touch the project skips this workflow.
  Do not let the user make its checks required without saying so
  (section 1 explains why).
- The rest is as in section 1. Without a `Dockerfile`, leave the
  `image` job out.

The Dependabot entries go in `.github/dependabot.yml` at the repository
root (one file per repository), under `updates:`:

```yaml
  - package-ecosystem: maven
    directory: /<path>
    schedule:
      interval: weekly
    # here, the whole ignore list of the maven entry of section 2
  - package-ecosystem: docker
    directory: /<path>
    schedule:
      interval: weekly
    ignore:
      - dependency-name: eclipse-temurin
```

- Each entry carries the `ignore` list of section 2 for its ecosystem. If
  the root file already has the entry that covers the project without
  that list, give the lines it lacks.
- `docker` only with a `Dockerfile`.
- When the root `pom.xml` lists the project in its `<modules>`, one
  `maven` entry with `directory: /` covers the root and the project:
  give that one instead of `maven` with `/<path>`, once.
- `github-actions` with `directory: /` and `docker-compose` with
  `directory: /` for a root `compose.yaml` cover the whole repository:
  give them only if the root file does not have them yet.
- Without a root `dependabot.yml`, give the whole file: `version: 2`,
  `updates:` and the entries.

**Verify** as in section 3, from the places the workflow runs them: the
build command from the project folder, and the image build with the
workflow's context and file. From the repository root, when the
context is the root:

```bash
tag="horreo-verify/<project>:$(date +%Y%m%d%H%M%S)"
docker build -f <path>/Dockerfile -t "$tag" .
docker image rm "$tag"
```

Then say that nothing was written, and that the workflow runs for the
first time when it is pushed in the repository root.

## Without Python

Only the manifest is read with Python; follow [manifest.md](manifest.md)
to read `stack.java` by hand.
