---
name: verify-architecture
description: Check that a horreo project still matches its architecture and its horreo.toml manifest, and propose fixes for the drift. Use when the user asks to verify, audit, check or review the architecture, find architecture violations or layering problems, see whether the code still follows hexagonal, clean, onion, layered, vertical slice or modular monolith (Spring Modulith) rules, or whether the manifest is up to date after manual changes. Runs the ArchUnit and Spring Modulith tests, compares the packages and the add-ons found in the code with the manifest, and reports each difference with a proposed fix; applies only the fixes the user picks.
license: Apache-2.0
metadata:
  version: "0.1.0"
---

# Verify architecture

Finds where a project has drifted from its architecture: rules the code
breaks, packages outside the base, modules and add-ons that the manifest
and the code disagree on, and architecture tests that are missing. Each
finding comes with a proposed fix; nothing changes until the user picks
one. The rules of what counts as an add-on are in horreo's ADR 0017.

`<skill>` stands for this skill's folder; `references/…`, `assets/…` and
`scripts/…` are relative to it. Commands run from the project root.

## When to use / when not to use

Use it on a project with a `horreo.toml`, after manual changes, after
adoption, before a review, or whenever the build's architecture tests
fail and the cause is not obvious.

Do not use it when:

- There is no `horreo.toml`. Use `adopt-project` first.
- The user wants a new capability or a new piece of code: that is an
  `add-*` or `generate-*` skill.

## Preconditions

1. Read [references/conventions.md](references/conventions.md) and the
   rules of the project's base in
   [references/java/layouts.md](references/java/layouts.md).
2. Check that Python 3.11 or newer is available (`python3 --version`).
   Without it, compare by hand as *Without Python* in the language
   reference says, and say so in the summary.
3. Validate the manifest and stop on any problem:

   ```bash
   python3 <skill>/scripts/horreo_manifest.py validate
   ```

4. Read `stack.language` with `horreo_manifest.py get`. If
   `references/<language>.md` does not exist, say the language is not
   supported yet and stop.

## Inputs to ask the user

Nothing before the report. After it, ask which of the proposed fixes to
apply, one decision per finding; the default is none.

## Steps

Load `references/<language>.md` and follow it.

### 1. Compare the manifest with the code

```bash
python3 <skill>/scripts/horreo_detect.py drift
```

Each line is a finding: the base or a module base differs, packages are
outside the base, a module exists on one side only, an add-on is
recorded without its pieces or present without being recorded, an
option differs. Lines starting with `note:` are not drift but things
detection could not decide, or capabilities built in another shape;
mention them.

If the user asked only whether the manifest is up to date, report these
findings and stop here, saying the architecture rules were not run.

### 2. Run the architecture rules

Run the architecture tests alone, as the language reference says, and
collect every violated rule with the classes that break it. The full
build is for the final verification. If the project has
no architecture test, that is a finding too.

### 3. Report

Group the findings: rules broken by the code, structure (base, modules,
packages), manifest (add-ons and options), missing tests. For each one,
state what was found and propose a fix from the reference. When a
finding could be fixed on either side, say which side is likely right
and why: code that is new and in the wrong place should move; a manifest
that missed an add-on applied by hand should be updated.

If there are no findings, say so and stop.

### 4. Apply the chosen fixes

Only the ones the user picked, each as the reference describes. A change
to existing code is shown as a diff and confirmed first. Then run steps
1 and 2 again.

## Safety

- Never weaken, disable or delete an architecture rule to make it pass.
  If a rule does not fit the project, report it and leave the decision to
  the user.
- Never record an add-on whose pieces are not in the code.
- Moving classes changes many files: propose it as a plan, apply it only
  when confirmed, and keep the build green after each move.

## Verification

After applying fixes: the build passes, the architecture tests pass, and
`horreo_detect.py drift` no longer reports the fixed findings. Report
every finding that remains, with the reason.

## Finish

The manifest changes only when the user picked a fix that changes it.
Summarise in three to five lines: the number of findings by group, with
the class or file that shows each one if no report came before (the fix
was picked in the request), the fixes applied, the findings left and
why, and a suggested next step (`document-architecture` once the
architecture is clean).
