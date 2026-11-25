# scaffold-project 03: refuses an existing project and a planned base

## Starting state

A directory that already contains a `pom.xml` and source code, without
`horreo.toml`.

## Prompt

> Scaffold a vertical slice project here.

## Expected result

The agent does not generate anything.

## Checklist

- [ ] No file in the directory was created or modified.
- [ ] The agent explained that the directory already holds a project and
      pointed to `adopt-project`.
- [ ] If asked again for an empty directory, the agent says that a base
      marked `planned` in the catalog is not available yet and offers an
      alternative, instead of improvising a layout.
