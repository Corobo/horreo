# verify-architecture 01: nothing to report

## Starting state

A copy of `examples/java-modular-monolith-shop`. Docker running.

## Prompt

> Check that the architecture of this project is still right.

## Expected result

No drift, `ModularityTest` and the three modules' `ArchitectureTest`
pass, and the agent says there are no findings.

## Checklist

- [ ] `horreo_detect.py drift` was run and printed `drift: none`.
- [ ] The architecture tests were run and their result reported.
- [ ] No file changed.
