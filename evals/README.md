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
under [automated/](automated); each of the 25 skills has at least one.
Each runs in a sandbox with only the horreo plugin loaded, starting from
the state its `start.sh` (or other scaffold script) builds, and is
scored by graders: the skill that was used, the files written and what
they contain, and what the agent answered. Its `description` names the
case below that it automates.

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
| [add-rest-api/04-hexagonal-read-model](automated/add-rest-api/04-hexagonal-read-model) | A counterpart of [add-rest-api 02](add-rest-api/02-hexagonal-cqrs.md): one `GET` on the query port of `java-hexagonal-shipping`, with the operation given and confirmed in the prompt |
| [add-rest-api/05-already-applied](automated/add-rest-api/05-already-applied) | A negative counterpart of [add-rest-api 01](add-rest-api/01-layered-crud.md): `java-layered-catalog` already has `rest-api` |
| [add-cqrs/01-empty-hexagonal](automated/add-cqrs/01-empty-hexagonal) | [add-cqrs 01](add-cqrs/01-empty-hexagonal.md), confirmed in the prompt |
| [add-cqrs/02-mixed-service](automated/add-cqrs/02-mixed-service) | [add-cqrs 02](add-cqrs/02-mixed-service.md), up to the proposal: nothing moves before the user confirms |
| [add-messaging-publisher/04-layered-kafka](automated/add-messaging-publisher/04-layered-kafka) | A layered counterpart of [add-messaging-publisher 01](add-messaging-publisher/01-kafka-outbox.md): a price-changed event of `java-layered-catalog` to Kafka, with the event given and confirmed in the prompt |
| [add-messaging-publisher/03-persistence-missing](automated/add-messaging-publisher/03-persistence-missing) | [add-messaging-publisher 03](add-messaging-publisher/03-without-persistence.md) |
| [add-messaging-consumer/05-hexagonal-kafka](automated/add-messaging-consumer/05-hexagonal-kafka) | A counterpart of [add-messaging-consumer 02](add-messaging-consumer/02-kafka-dlt.md): a first listener in `java-hexagonal-orders`, which already publishes to Kafka, with the producer's contract in the prompt. Of the error handling it checks that `InvalidEventException` is not retried and that the dead-letter topic is in the AsyncAPI document, not the `DeadLetterPublishingRecoverer` or the back-off |
| [add-messaging-consumer/04-already-applied](automated/add-messaging-consumer/04-already-applied) | A negative counterpart of [add-messaging-consumer 03](add-messaging-consumer/03-vertical-slice-kafka.md): `java-vertical-slice-inventory` already has `messaging-consumer` |
| [add-projections/03-payment-summary](automated/add-projections/03-payment-summary) | A counterpart of [add-projections 01](add-projections/01-order-summary.md): a payment summary in `java-hexagonal-checkout`, fed by events its listener already receives, with facts, state and names given in the prompt |
| [add-projections/02-missing-requirements](automated/add-projections/02-missing-requirements) | [add-projections 02](add-projections/02-missing-requirements.md), on `java-clean-billing` |
| [add-scheduled-jobs/03-layered-first-lock](automated/add-scheduled-jobs/03-layered-first-lock) | A layered counterpart of [add-scheduled-jobs 01](add-scheduled-jobs/01-expire-orders.md): a nightly job in `java-layered-catalog`, which has no ShedLock yet, with the job given and confirmed in the prompt |
| [add-scheduled-jobs/02-without-persistence](automated/add-scheduled-jobs/02-without-persistence) | [add-scheduled-jobs 02](add-scheduled-jobs/02-without-persistence.md) |
| [add-auth/04-layered-one-role](automated/add-auth/04-layered-one-role) | A layered counterpart of [add-auth 01](add-auth/01-modular-monolith-roles.md): one role on one operation of `java-layered-catalog`, with the role given and the changes approved in the prompt |
| [add-auth/03-without-rest-api](automated/add-auth/03-without-rest-api) | [add-auth 03](add-auth/03-without-rest-api.md) |
| [add-observability/01-vertical-slice-defaults](automated/add-observability/01-vertical-slice-defaults) | [add-observability 01](add-observability/01-vertical-slice-defaults.md), with the defaults accepted in the prompt |
| [add-observability/03-observability-already-applied](automated/add-observability/03-observability-already-applied) | A negative counterpart of [add-observability 01](add-observability/01-vertical-slice-defaults.md): `java-modular-monolith-shop` already has `observability` |
| [add-container-setup/02-kafka-publisher](automated/add-container-setup/02-kafka-publisher) | [add-container-setup 02](add-container-setup/02-kafka-publisher.md), up to the files: nothing is built or started |
| [add-container-setup/04-container-files-complete](automated/add-container-setup/04-container-files-complete) | A negative counterpart of [add-container-setup 01](add-container-setup/01-modular-monolith-everything.md): `java-modular-monolith-shop` already has every file and service |
| [add-github-actions/02-without-dockerfile](automated/add-github-actions/02-without-dockerfile) | [add-github-actions 02](add-github-actions/02-without-dockerfile.md), with the main branch and Dependabot answered in the prompt |
| [add-github-actions/03-workflow-exists](automated/add-github-actions/03-workflow-exists) | A negative counterpart of [add-github-actions 01](add-github-actions/01-with-dockerfile.md): `java-modular-monolith-shop` already has `ci.yml` |
| [add-event-sourcing/02-aggregate-without-events](automated/add-event-sourcing/02-aggregate-without-events) | [add-event-sourcing 02](add-event-sourcing/02-aggregate-without-events.md), with the event agreed and the changes approved in the prompt |
| [add-event-sourcing/03-layered-refused](automated/add-event-sourcing/03-layered-refused) | [add-event-sourcing 03](add-event-sourcing/03-refused.md), its layered half |
| [add-saga/04-checkout-delivery](automated/add-saga/04-checkout-delivery) | A counterpart of [add-saga 01](add-saga/01-order-fulfilment.md): a second saga in `java-hexagonal-checkout`, with its steps, compensation, outcomes and contracts given in the prompt |
| [add-saga/02-missing-consumer](automated/add-saga/02-missing-consumer) | [add-saga 02](add-saga/02-missing-consumer.md), up to the offer of `add-messaging-consumer` |
| [add-saga/03-rabbitmq-without-publisher](automated/add-saga/03-rabbitmq-without-publisher) | [add-saga 03](add-saga/03-refused.md), the refusal: the missing add-on and the broker are named and nothing changes. What the manual case expects about the email that cannot be compensated is not checked |
| [adopt-project/01-example-without-manifest](automated/adopt-project/01-example-without-manifest) | [adopt-project 01](adopt-project/01-example-without-manifest.md), with the proposal accepted in the prompt: the manifest written has the example's project values, base, naming and five add-ons with their options, and the reply gives evidence |
| [adopt-project/03-old-stack](automated/adopt-project/03-old-stack) | [adopt-project 03](adopt-project/03-old-stack.md) |
| [verify-architecture/03-manifest-behind-the-code](automated/verify-architecture/03-manifest-behind-the-code) | [verify-architecture 03](verify-architecture/03-manifest-behind-the-code.md), with the fix picked in the prompt |
| [verify-architecture/01-clean-project](automated/verify-architecture/01-clean-project) | [verify-architecture 01](verify-architecture/01-clean-project.md), its first and last items: no drift and no change. The architecture tests cannot run, so it checks that the reply says so instead of reporting them as passing |
| [document-architecture/02-existing-records](automated/document-architecture/02-existing-records) | [document-architecture 02](document-architecture/02-existing-records.md), with the questions answered in the prompt |
| [document-architecture/03-second-run-changes-nothing](automated/document-architecture/03-second-run-changes-nothing) | The item "Running the skill again changes no file" of [document-architecture 01](document-architecture/01-modular-monolith.md), on `java-layered-catalog` with the section and three records already written |
| [upgrade-java-spring-boot/01-legacy-stops-before-baseline](automated/upgrade-java-spring-boot/01-legacy-stops-before-baseline) | [upgrade-java-spring-boot 01](upgrade-java-spring-boot/01-legacy-to-boot-4.md), as far as it goes without a JDK 8, a container runtime or a network: the plan names the versions of the path in order, the reply says what the baseline build needs, and no recipe runs |
| [upgrade-java-spring-boot/03-already-current](automated/upgrade-java-spring-boot/03-already-current) | [upgrade-java-spring-boot 03](upgrade-java-spring-boot/03-already-current.md) |

What stays manual: the sandbox has no network, so the Maven build and
the checks that need it (tests, a violation that breaks
`ArchitectureTest`) are not run, and it does not let the agent write
under `.mvn/`, so `.mvn/maven.config` is not checked. The examples in CI
build the same templates. Runs are not repeatable to the letter, so a
failure is a case to look at, not proof of a regression.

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
The twelve cases of `add-rest-api`, `add-cqrs`, `add-messaging-publisher`,
`add-messaging-consumer`, `add-projections` and `add-scheduled-jobs`,
run on 2026-12-19 with Claude Code 2.1.352, cost about 18.80 USD for
three runs each and all passed. A first pass had left three cases short:
when `add-messaging-publisher` stopped for lack of `persistence` and when
`add-messaging-consumer` found itself already applied, the reply did not
always name the skill to use next, which their wording now asks for
(and that of `add-rest-api`, for consistency); the third was a grader
that did not allow more exceptions in a list. `file_exists` only sees
files created during the run, so a file the starting state already has
(`pom.xml`, `horreo.toml`, `ArchitectureTest.java`) is checked with a
`regex` on its content, and `path: src/**` with `exists: false` checks
that a run that must stop created nothing. Case names are unique across
skills, because `--case` and the report go by the name alone.
The thirteen cases of `add-auth`, `add-observability`,
`add-container-setup`, `add-github-actions`, `add-event-sourcing` and
`add-saga`, run the same day, cost about 19.90 USD for three runs each,
7.10 of them for the second saga of `java-hexagonal-checkout`, and all
passed. A first pass had left two cases of `add-saga` short: when
`messaging-consumer` was missing, the reply offered to apply it without
naming `add-messaging-consumer`, which its wording now asks for; and one
summary of three did not say that the add-on is experimental, in a case
whose prompt said the user already knew, a sentence the prompt no longer
has. The sandbox lets the agent write under `.github/`, so the workflow
and the Dependabot file are checked like any other file. It has no
container runtime: the case of `add-container-setup` checks the files.
Its grader on the reply only looks for a negation next to Docker, the
image or compose, which does not prove the reply says that nothing was
built or started.
The eight cases of `adopt-project`, `verify-architecture`,
`document-architecture` and `upgrade-java-spring-boot`, run the same day,
cost about 6.95 USD for three runs each and all passed. Earlier passes
had left four of them short, each time on a grader of the reply while
the files were right. `verify-architecture/01-clean-project` and
`document-architecture/03-second-run-changes-nothing` passed two runs of
three once each, and
`upgrade-java-spring-boot/01-legacy-stops-before-baseline` two of three
and then one of three: their graders did not know one more way of saying
"no drift", "nothing changed" or "JDK 8 is needed".
`upgrade-java-spring-boot/03-already-current` failed the single run of a
first trial on the grader that looks for the two versions.
These skills are measured without a build: detection, drift and the
diagram are scripts inside the skills, so the manifest, the README
section and the decision records are checked as files. The upgrade
itself needs a network, Maven and older JDKs, so its two cases only
cover where it stops: a project already on the last step, and a legacy
project whose baseline cannot be built, for which it names the versions
of the path in order and says what it needs. `git` does not run inside
the sandbox either, so no branch or commit is checked. The same day,
eleven older cases were run again, three runs each, for about 8.70 USD,
and all passed: three whose skill now names the `add-*` skill of a
missing requirement, seven with a grader that had been too loose (a bare
`already`, `only` or `get`, or a `src/**` that the skill would never
write to), and `add-event-sourcing/02-aggregate-without-events`, whose
prompt no longer says that the user knows the add-on is experimental.
The grader of `add-messaging-consumer/04-already-applied` took seven
passes, four of them short of three runs of three: a correct reply may
call the add-on by its id or "the consumer add-on", on the line that
says "already" or on the next one. A review then found four graders of
the eight lifecycle cases that passed on a wrong reply or missed a
command: "the manifest does not match the code" counted as no drift,
records that "already exist" as nothing changed, a `25` anywhere as Java
25, and `./mvnw test` was not seen as a build. They are stricter now,
and their four cases, run again three times each for about 3.40 USD, all
passed; `upgrade-java-spring-boot/03-already-current` had first passed
two runs of three, for a correct reply that the grader of "already on
the target" did not know.
A second review found one more of the kind: that grader of
`upgrade-java-spring-boot/03-already-current` passed on "currently on
4.2.0, which is not the latest", and no other grader of the case fails
for an agent that changes nothing and says so. Its pattern now wants the
adverb and the target in one sentence with no negation between them, and
a narrow `llm` grader stands next to it. The reply graders of the
nineteen cases were then tried against the opposite reply of an agent
that changes nothing. `says-no-drift` of
`verify-architecture/01-clean-project` is less than half as long,
rejects "only part of the manifest matches the code" and has an `llm`
grader next to it, and so has `says-exists` of
`add-github-actions/03-workflow-exists`, a bare `already` or `exists`
that "no workflow exists yet" passes. Those three cases, run again three
times each for 2.83 USD, all passed.
`says-complete` of `add-container-setup/04-container-files-complete` was
a bare `already` too, which "the compose file lacks a service; the
Dockerfile already exists" passed. Its pattern now wants what the
project has ("everything", "every add-on", "the image and the local
setup", "all in place") in one sentence, with no negation between
"has" and it and no "but", "except", "lacks" or "missing" after it, and
it has no `llm`
grader. This case did not pass three runs of three at first: three
passes gave one, two and two (2.21 USD), twice because a judge voted
against a right reply and once because the pattern did not know one. The
pattern was widened for that reply and passes the nine real replies
kept; a further pass with the widened pattern gave three of three
(0.72 USD). The judge of an `llm`
grader is a small model. Tried on replies given to it word for word
(thirty runs, 2.91 USD) and in the passes above, it voted against right
replies with four of nine criteria, and one that passed three right
replies in the trial failed a fourth in a pass. The three criteria kept
are one sentence each; they passed every right reply they met and failed
every wrong one tried.
`says-complete` is still a positive pattern with no other grader behind
it: "the project has everything apart from a Kafka service" passes, and
so does "it has every file" followed by a sentence that reports a
missing service. A negation before the verb is not seen either: "the
project does not have everything" and "not everything is already there"
pass.
Other reply graders of these cases still pass on a reply that says the
opposite with the same words; behind them there is at most a check that
no file changed, or an `llm` grader on another claim: `says-applied` of `add-messaging-consumer/04-already-applied`,
`add-rest-api/05-already-applied` and
`add-observability/03-observability-already-applied` ("the manifest has
no messaging-consumer", "I added it; persistence was already there"),
`names-the-broker` of `add-saga/03-rabbitmq-without-publisher`,
`says-what-the-baseline-needs` of
`upgrade-java-spring-boot/01-legacy-stops-before-baseline` ("the project
uses JDK 8; no container was started"), `says-rules-not-run` of
`verify-architecture/03-manifest-behind-the-code` ("the rules are not
broken; I ran them"), `says-nothing-changed` of
`document-architecture/03-second-run-changes-nothing` ("I updated the
README section; the records are unchanged"), and the graders that only
look for a name (`cqrs`, `hexagonal`, `add-persistence`,
`upgrade-java-spring-boot`).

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
