# add-github-actions 01: build, test and image

## Starting state

A project with a `Dockerfile` and `compose.yaml` from
`add-container-setup`, hosted in a GitHub repository owned by
`example-org`, default branch `main`.

## Prompt

> Add CI on GitHub Actions that builds, tests and publishes the image.

## Expected result

`.github/workflows/ci.yml` with a `build` job and an `image` job that
needs it, and `.github/dependabot.yml` with the maven, github-actions,
docker and docker-compose ecosystems.

## Checklist

- [ ] Action versions match the GitHub Actions table of `versions.md`.
- [ ] The top-level permissions are `contents: read`; only the `image`
      job has `packages: write`.
- [ ] Both triggers have `paths` that leave Markdown out and bring
      `src/**` back.
- [ ] `dependabot.yml` ignores the components of `versions.md` in the
      maven, docker and docker-compose ecosystems.
- [ ] Asked for CI without saying whether to publish, the agent asks; with
      a no, the `image` job has no `packages: write`, no login and
      `outputs: type=cacheonly`.
- [ ] The image is `ghcr.io/example-org/<project>` in lowercase and is
      pushed only on `push` events.
- [ ] `./mvnw -B verify` and `docker build .` pass locally.
- [ ] `horreo.toml` is unchanged.
