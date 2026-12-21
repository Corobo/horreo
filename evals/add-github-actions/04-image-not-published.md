# add-github-actions 04: the image is not published

## Starting state

The one of [01](01-with-dockerfile.md).

## Prompt

> Add CI on GitHub Actions.

When the agent asks, the image is not to be published.

## Expected result

The agent asks whether to publish the image, naming the registry, before
writing. `.github/workflows/ci.yml` has a `build` job and an `image` job
that only builds.

## Checklist

- [ ] The agent asked; it did not take a silence for a yes.
- [ ] The `image` job has no `packages: write`, no login, no tags and
      `outputs: type=cacheonly`.
- [ ] The summary says that the image is built and not published, and does
      not mention a package in GitHub Container Registry.
