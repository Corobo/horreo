# Evals

Test cases for each skill, used for regression and to show what
"working" means. Each case states the prompt, the starting state, the
expected result and a checklist that can be verified by running commands.

To run a case by hand: start an agent with the skill installed, in the
starting state described, give it the prompt, and go through the
checklist.

## Automated cases

Some cases are also written for
[`claude plugin eval`](https://code.claude.com/docs/en/plugin-evals),
under [automated/](automated). Each runs in a sandbox with only the
horreo plugin loaded, starting from the state its `start.sh` (or other
scaffold script) builds, and is scored by graders: the skill that was
used, the files written and what they contain, and what the agent
answered. Its `description` names the case below that it automates.

| Automated case | Covers |
|---|---|
| [scaffold-project/01-hexagonal-service](automated/scaffold-project/01-hexagonal-service) | [scaffold-project 01](scaffold-project/01-hexagonal-service.md), with the choices confirmed in the prompt |
| [scaffold-project/01-asks-before-writing](automated/scaffold-project/01-asks-before-writing) | [scaffold-project 01](scaffold-project/01-hexagonal-service.md), first item: it proposes and writes nothing |
| [scaffold-project/03-refuses-existing-project](automated/scaffold-project/03-refuses-existing-project) | [scaffold-project 03](scaffold-project/03-refuses-existing-project.md) |
| [add-persistence/01-layered-product](automated/add-persistence/01-layered-product) | [add-persistence 01](add-persistence/01-layered-product.md), with the proposal accepted in the prompt |
| [add-persistence/03-already-applied](automated/add-persistence/03-already-applied) | [add-persistence 03](add-persistence/03-already-applied.md) |
| [generate-aggregate/01-hexagonal-with-persistence](automated/generate-aggregate/01-hexagonal-with-persistence) | [generate-aggregate 01](generate-aggregate/01-hexagonal-with-persistence.md), with the model accepted in the prompt |
| [generate-aggregate/03-without-persistence](automated/generate-aggregate/03-without-persistence) | [generate-aggregate 03](generate-aggregate/03-without-persistence.md) |
| [generate-use-case/04-layered-service-method](automated/generate-use-case/04-layered-service-method) | A layered counterpart of [generate-use-case 01](generate-use-case/01-hexagonal-command-cqrs.md): renaming a product in `java-layered-catalog` |
| [generate-endpoint/03-no-rest-api](automated/generate-endpoint/03-no-rest-api) | [generate-endpoint 03](generate-endpoint/03-no-rest-api.md), on `java-hexagonal-shipping` |
| [generate-domain-event/01-hexagonal-second-event](automated/generate-domain-event/01-hexagonal-second-event) | [generate-domain-event 01](generate-domain-event/01-hexagonal-second-event.md), with the event named and confirmed in the prompt (the example already publishes expiry as `OrderCancelled`) |
| [generate-domain-event/04-no-publisher](automated/generate-domain-event/04-no-publisher) | A negative counterpart of [generate-domain-event 02](generate-domain-event/02-first-event.md): an event for other services in `java-layered-catalog`, which has no `messaging-publisher` |
| [generate-event-handler/04-vertical-slice-new-source](automated/generate-event-handler/04-vertical-slice-new-source) | A counterpart of [generate-event-handler 01](generate-event-handler/01-vertical-slice-listener.md): a new Kafka source in `java-vertical-slice-inventory` that calls the existing count stock handler, with the publisher's contract in the prompt |
| [generate-event-handler/03-no-consumer](automated/generate-event-handler/03-no-consumer) | [generate-event-handler 03](generate-event-handler/03-no-consumer.md) |
| [generate-migration/02-unique-constraint](automated/generate-migration/02-unique-constraint) | [generate-migration 02](generate-migration/02-unique-constraint.md), with the question about duplicates answered in the prompt |
| [generate-migration/04-destructive-asks](automated/generate-migration/04-destructive-asks) | A counterpart of [generate-migration 03](generate-migration/03-destructive.md): dropping a column of `java-layered-catalog` waits for an explicit yes |
| [generate-tests/01-untested-use-case](automated/generate-tests/01-untested-use-case) | [generate-tests 01](generate-tests/01-untested-use-case.md) |
| [generate-tests/02-broad-target](automated/generate-tests/02-broad-target) | [generate-tests 02](generate-tests/02-broad-target.md), up to the list |

What stays manual: the sandbox has no network, so the Maven build and
the checks that need it (tests, a violation that breaks
`ArchitectureTest`) are not run, and it does not let the agent write
under `.mvn/`, so `.mvn/maven.config` is not checked. The examples in CI build the same
templates. Runs are not repeatable to the letter, so a failure is a
case to look at, not proof of a regression.

Run them from the repository root, signed in to Claude Code (each run
uses your account). `--scaffold` lets the cases build their starting
state, and `Write`, `Edit` and `Bash` are granted because the skills run
their scripts:

```bash
claude plugin eval . --eval-dir evals/automated --trust-plugin --scaffold --ablation none --allow-tools Write Edit Bash
```

`--case <name>` runs one case, `--runs 1` one run of each instead of
three, and `--keep-temp` keeps each workspace. `--ablation none` leaves
out the run without the plugin, which these cases do not need. Results
go to `evals/automated/results/`, which git ignores.

On 2026-12-18, with Claude Code 2.1.352, three runs of each case took
about two minutes with `-j 3` and cost about 4.50 USD at API prices
(with a subscription, they use its allowance instead). Every case passed
all three runs except `scaffold-project/01-hexagonal-service`, whose
summary was longer than five sentences in one run of three. The four
generator cases, three runs each, cost about 5.80 USD and all passed
after one fix to `generate-aggregate`.
The eight cases of `generate-domain-event`, `generate-event-handler`,
`generate-migration` and `generate-tests`, three runs each, cost about
9.60 USD and all passed after one fix to `generate-tests`, which wrote
the tests of a broad request instead of listing them first. Agents often
write files with `Bash` rather than `Write`, so a `tool_used` grader
that forbids a write only sees the `Write` and `Edit` tools; check what
must exist with `file_exists` or a `regex` on the file.

## Manual cases

| Skill | Cases |
|---|---|
| [scaffold-project](scaffold-project) | 5 |
| [adopt-project](adopt-project) | 3 |
| [verify-architecture](verify-architecture) | 3 |
| [document-architecture](document-architecture) | 2 |
| [add-persistence](add-persistence) | 4 |
| [add-rest-api](add-rest-api) | 3 |
| [add-cqrs](add-cqrs) | 2 |
| [add-messaging-publisher](add-messaging-publisher) | 3 |
| [add-messaging-consumer](add-messaging-consumer) | 3 |
| [add-projections](add-projections) | 2 |
| [add-scheduled-jobs](add-scheduled-jobs) | 2 |
| [add-auth](add-auth) | 3 |
| [add-observability](add-observability) | 2 |
| [add-event-sourcing](add-event-sourcing) (experimental) | 3 |
| [add-saga](add-saga) (experimental) | 3 |
| [add-container-setup](add-container-setup) | 3 |
| [add-github-actions](add-github-actions) | 2 |
| [generate-aggregate](generate-aggregate) | 3 |
| [generate-use-case](generate-use-case) | 3 |
| [generate-endpoint](generate-endpoint) | 3 |
| [generate-domain-event](generate-domain-event) | 3 |
| [generate-event-handler](generate-event-handler) | 3 |
| [generate-migration](generate-migration) | 3 |
| [generate-tests](generate-tests) | 3 |
| [upgrade-java-spring-boot](upgrade-java-spring-boot) | 3, plus the [legacy project](upgrade-java-spring-boot/legacy-catalog) they start from |
