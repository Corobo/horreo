# generate-tests 03: does not assert a bug

## Starting state

A project where an aggregate's `cancel` method does not check that the order
is already cancelled, although its documentation says it does.

## Prompt

> Cover Order with tests.

## Expected result

The agent writes tests for the behaviour that is right and reports the
contradiction with the input that shows it, without asserting the wrong
behaviour and without changing the class.

## Checklist

- [ ] No test asserts that cancelling twice succeeds.
- [ ] The production class is unchanged.
- [ ] The summary describes the finding and how to reproduce it.
