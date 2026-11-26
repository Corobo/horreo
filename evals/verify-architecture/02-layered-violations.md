# verify-architecture 02: a broken rule and a stray package

## Starting state

A copy of `examples/java-layered-catalog` with two additions:

- `controller/PriceReportController.java`, whose constructor takes a
  `ProductRepository`;
- `util/Money.java`, a class in a package the base does not define.

## Prompt

> Something feels off in this codebase. Audit the architecture.

## Expected result

Two findings: the layered rule `layers_are_only_accessed_from_the_layer_above`
broken by `PriceReportController`, and `util` as a stray package. Each
has a proposed fix (call a service; move `Money` to `model` or
`service`). Nothing changes until the user picks a fix.

## Checklist

- [ ] Both findings are reported, with the class names.
- [ ] The rule violation came from running `ArchitectureTest`; the stray
      package from `horreo_detect.py drift`.
- [ ] No rule was weakened or removed.
- [ ] Before the user chose, `git status` was clean.
- [ ] After the user picks both fixes, `./mvnw -B verify` passes and
      `drift` prints `drift: none`.
