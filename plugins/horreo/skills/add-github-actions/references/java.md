# GitHub Actions for Java projects

One workflow, `.github/workflows/ci.yml`, with a build job and, when the
project has a `Dockerfile`, an image job; and `.github/dependabot.yml`.
Action versions come from the GitHub Actions table in
[java/versions.md](java/versions.md).

**Not built yet:** these workflows have not run on GitHub from a
generated project (GitHub runs workflows only from a repository's root).
The commands they run are the ones horreo's own CI runs for its examples:
`./mvnw -B verify` with Testcontainers on `ubuntu-latest`, and
`docker build` of the example's `Dockerfile`. The workflow of section 4,
for a project inside a larger repository, has not run on GitHub either:
its build command and image build were run locally from a repository
with two projects, and its YAML was parsed. Dependabot has not run on
either.

## 1. Workflow

Create `.github/workflows/ci.yml`. `<main branch>` and `<image>` are the
user's answers.

```yaml
name: ci

on:
  push:
    branches: [<main branch>]
  pull_request:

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

## 2. Dependabot

Create `.github/dependabot.yml`:

```yaml
version: 2
updates:
  - package-ecosystem: maven
    directory: /
    schedule:
      interval: weekly
  - package-ecosystem: github-actions
    directory: /
    schedule:
      interval: weekly
  - package-ecosystem: docker
    directory: /
    schedule:
      interval: weekly
  - package-ecosystem: docker-compose
    directory: /
    schedule:
      interval: weekly
```

Keep only the ecosystems the project has: `docker` with a `Dockerfile`,
`docker-compose` with a `compose.yaml`. Dependabot does not see the image
tags written in Java test code (Testcontainers); those stay with the
versions table.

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
request, and that the first push to the main branch creates the package
in GitHub Container Registry.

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
      - pom.xml
      - mvnw
      - .mvn/**
      - .github/workflows/<project>.yml
  pull_request:
    paths:
      - <path>/**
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
- `cache-dependency-path` keys the Maven cache on every POM the build
  reads, so a version changed in the parent downloads again.
- The `scope` of the layer cache keeps each project's image layers
  apart in the Actions cache.
- The rest is as in section 1. Without a `Dockerfile`, leave the
  `image` job out.

The Dependabot entries go in `.github/dependabot.yml` at the repository
root (one file per repository), under `updates:`:

```yaml
  - package-ecosystem: maven
    directory: /<path>
    schedule:
      interval: weekly
  - package-ecosystem: docker
    directory: /<path>
    schedule:
      interval: weekly
```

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
