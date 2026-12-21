# add-github-actions 03: a service inside a monorepo

## Starting state

The repository of
[add-container-setup 05](../add-container-setup/05-inside-a-monorepo.md),
after that case: `services/orders-service/` has a `Dockerfile` built from
the root, and the root has `.github/dependabot.yml` with only the
`github-actions` ecosystem. The root also has
`contracts/events/orders-service.yaml`, the AsyncAPI document of the
events this service publishes.

## Prompt

> Set up CI on GitHub Actions for orders-service. The main branch is
> `main`, images go to `ghcr.io/acme-dev/orders-service`, and yes to
> Dependabot.

## Expected result

The skill says the service is inside a larger repository, writes no
file, and gives a workflow for `.github/workflows/orders-service.yml` at
the root and the Dependabot entries.

## Checklist

- [ ] No `.github/` in the service folder, and `git status` shows no
      change anywhere; the git index was not touched.
- [ ] The workflow is named `orders-service`, has a concurrency group
      `orders-service-${{ github.ref }}`, and filters both triggers with
      `paths` on `services/orders-service/**`, its Markdown left out and
      its `src/**` brought back, the contract, `pom.xml`, `mvnw`,
      `.mvn/**` and the workflow file.
- [ ] The build job runs `../../mvnw -B verify` in
      `services/orders-service`, with `cache-dependency-path` listing
      both POMs.
- [ ] The image job builds with `context: .` and
      `file: services/orders-service/Dockerfile`, with a layer cache
      `scope` of its own.
- [ ] Dependabot: `docker` for `/services/orders-service`, and `maven`
      for `/` only if the root POM lists the service in `<modules>`
      (otherwise `/services/orders-service`); `github-actions` is not
      repeated.
