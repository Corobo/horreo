# GitHub Actions for Java projects

One workflow, `.github/workflows/ci.yml`, with a build job and, when the
project has a `Dockerfile`, an image job; and `.github/dependabot.yml`.
Action versions come from the GitHub Actions table in
[java/versions.md](java/versions.md).

**Not built yet:** these workflows have not run on GitHub from a
generated project (GitHub runs workflows only from a repository's root).
The commands they run are the ones horreo's own CI runs for its examples:
`./mvnw -B verify` with Testcontainers on `ubuntu-latest`, and
`docker build` of the example's `Dockerfile`.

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

With a `Dockerfile`, run what the image job builds:

```bash
docker build -t <project>:ci .
```

Then tell the user that the workflow runs on their next push or pull
request, and that the first push to the main branch creates the package
in GitHub Container Registry.

## Without Python

Only the manifest is read with Python; follow [manifest.md](manifest.md)
to read `stack.java` by hand.
