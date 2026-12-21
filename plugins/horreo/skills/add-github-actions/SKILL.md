---
name: add-github-actions
description: Add continuous integration on GitHub Actions to an existing horreo project. Use when the user wants a CI pipeline, a GitHub workflow, to build and test on every push or pull request, Maven caching, Testcontainers in CI, or to build and publish a Docker image to GitHub Container Registry (GHCR). Writes a workflow that runs the full build with its tests and, when the project has a Dockerfile, builds the image with layer caching and pushes it on the main branch, plus Dependabot for dependencies, actions and base images. Reads the horreo.toml manifest and never changes it.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Add GitHub Actions

Writes the continuous integration of a project: every push and pull
request that changes more than documentation runs the full build with
its tests, and, when the project has a `Dockerfile`, the image is built
on every run and, if the user wants it, published from the main branch.
It is a delivery skill: it reads `horreo.toml` and never
writes it (horreo's ADR 0013).

In a project that is one of several in a repository (a monorepo), it
writes nothing: GitHub reads workflows only from the repository root,
which is not the project's to write, so it gives the workflow and the
Dependabot entries to add there (horreo's ADR 0025).

`<skill>` stands for this skill's folder; `references/…` is relative to
it. Commands run from the project root.

## When to use / when not to use

Use it when a horreo project hosted on GitHub needs CI.

Do not use it when:

- There is no `horreo.toml`. Offer `scaffold-project` for a new project or
  `adopt-project` for an existing one.
- The project is built elsewhere (GitLab CI, Jenkins). The steps are the
  same, but this skill writes only GitHub workflows.
- The user wants deployment. The workflow stops at a published image.

## Preconditions

1. Read [references/conventions.md](references/conventions.md). It applies
   to everything this skill writes.
2. Check that Python 3.11 or newer is available (`python3 --version`). If
   it is not, read the manifest by hand as described in
   [references/manifest.md](references/manifest.md), and say so in the
   summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Find out whether the project is inside a larger repository, as
   [references/conventions.md](references/conventions.md) says
   (*A project inside a larger repository*), and say which case applies
   when asking the inputs. GitHub runs workflows only from the
   repository root's `.github/workflows/`.
   - **The project is the repository root**, or there is no repository
     yet: stop if `.github/workflows/ci.yml` exists, and say so. If
     other workflows exist, read them and say which steps they already
     cover before writing a new one. Without a repository, say so; the
     files are still written, and they take effect once the project is
     pushed as a repository of its own. `mvnw` must be committed as
     executable (`git update-index --chmod=+x mvnw` if
     `git ls-files -s mvnw` does not show `100755`).
   - **Inside a larger repository**: write nothing, neither in the
     project folder (GitHub would never run it) nor at the root (it is
     not the project's). Read the root's `.github/workflows/` and
     `.github/dependabot.yml`; stop if a workflow already builds this
     project, and say which. The reference says what to give instead.
     Do not change the git index; if `git ls-files -s` does not show
     the wrapper the build uses as `100755`, say so.
5. Note whether a `Dockerfile` exists. Without one the workflow only
   builds and tests; suggest `add-container-setup` in the summary.
6. Read `stack.language` with `horreo_manifest.py get`. If
   `references/<language>.md` does not exist, say the language is not
   supported by this skill yet and stop. Do not improvise.

## Inputs to ask the user

Ask in one round, offering the defaults.

| Input | Default | Notes |
|---|---|---|
| Main branch | the repository's default branch, else `main` | Images are published only from it |
| Publish the image | yes, to GitHub Container Registry | Only with a `Dockerfile`; always ask, naming the registry. Accepting the defaults is a yes; no answer is not. If not, the image is built on every run to prove that it builds, and goes nowhere |
| Image name | `ghcr.io/<owner>/<project>`, lowercase | Only when it is published. `<owner>` comes from the `origin` remote; ask if there is none. Registry names must be lowercase |
| Contracts outside the project | the ones found, if any | Only inside a larger repository that keeps event or HTTP contracts in a folder of its own (AsyncAPI or OpenAPI documents): the files this project publishes or reads. A change to one of them builds the project |
| Dependabot | yes, without the versions horreo pins | Weekly updates for the actions and for the dependencies and images the project adds by itself. The versions of horreo's table, except the actions, are verified together, so Dependabot leaves them alone; the user may ask for updates to them too |

## Steps

Load `references/<language>.md` and follow it: the workflow, its image
job when there is a `Dockerfile`, and the Dependabot configuration.
Inside a larger repository, follow its section for that case: the same
jobs, run only when the project's files change, given as a workflow
for the repository root, with the Dependabot entries for the project's
folder.

## Safety

- Never overwrite an existing workflow or `dependabot.yml`: show the
  difference and get confirmation.
- Inside a larger repository, write no file at all, and leave the git
  index alone.
- Tag the image the verification builds with the name the reference
  gives, which no other project uses, and remove only that tag.
- Grant the workflow the least permissions it needs: read the contents,
  and write packages only in the job that publishes.
- Publish nothing the user did not agree to publish: if they were not
  asked or did not answer, give the image job that only builds.
- Never put a secret in the workflow. Publishing to GHCR uses the
  `GITHUB_TOKEN` GitHub gives every run.
- Do not push, open pull requests or change repository settings: the user
  does that.

## Verification

Run locally what the workflow will run: the build command of the
reference and, with a `Dockerfile`, the image build. A workflow file
cannot be run locally; say that it runs for the first time when the user
pushes, and what to look at in the Actions tab.

## Finish

The manifest is unchanged: this skill only reads it.

Summarise in three to five lines: when the workflow runs, what each job
does, where the image is published and when (or that it is only built),
what Dependabot updates and what it leaves alone, and that the first run
happens on the next push.

Inside a larger repository, after the summary, give the workflow file
and the Dependabot entries as listings, each with the path at the
repository root where it goes, and say that nothing was written: those
files belong to the repository root.
