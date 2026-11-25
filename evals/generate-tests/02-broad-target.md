# generate-tests 02: lists before writing

## Starting state

The `java-vertical-slice-inventory` example.

## Prompt

> Add whatever tests are missing.

## Expected result

The agent lists the classes without tests grouped by kind of test (for
example the two handlers, tested against the database), skips records and
configuration, and asks which to write.

## Checklist

- [ ] The list was shown before any test was written.
- [ ] Handlers get `@DataJpaTest` tests, not mocks of repositories.
- [ ] No test was written for records, `package-info` or generated code.
