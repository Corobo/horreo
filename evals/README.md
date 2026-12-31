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
under [automated/](automated); each of the 26 skills has at least one.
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
| [scaffold-project/06-child-of-parent](automated/scaffold-project/06-child-of-parent) | [scaffold-project 06](scaffold-project/06-inside-a-monorepo.md), with the choices and the changes to the parent confirmed in the prompt |
| [add-persistence/01-layered-product](automated/add-persistence/01-layered-product) | [add-persistence 01](add-persistence/01-layered-product.md), with the proposal accepted in the prompt |
| [add-persistence/03-already-applied](automated/add-persistence/03-already-applied) | [add-persistence 03](add-persistence/03-already-applied.md) |
| [generate-aggregate/01-hexagonal-with-persistence](automated/generate-aggregate/01-hexagonal-with-persistence) | [generate-aggregate 01](generate-aggregate/01-hexagonal-with-persistence.md), with the model accepted in the prompt |
| [generate-aggregate/03-without-persistence](automated/generate-aggregate/03-without-persistence) | [generate-aggregate 03](generate-aggregate/03-without-persistence.md) |
| [generate-use-case/04-layered-service-method](automated/generate-use-case/04-layered-service-method) | A layered counterpart of [generate-use-case 01](generate-use-case/01-hexagonal-command-cqrs.md): renaming a product in `java-layered-catalog` |
| [generate-endpoint/03-no-rest-api](automated/generate-endpoint/03-no-rest-api) | [generate-endpoint 03](generate-endpoint/03-no-rest-api.md), on `java-hexagonal-shipping` |
| [generate-endpoint/07-field-in-the-request](automated/generate-endpoint/07-field-in-the-request) | [generate-endpoint 07](generate-endpoint/07-field-in-the-request.md): it gives the reason and writes nothing. The variant is not checked |
| [generate-domain-event/01-hexagonal-second-event](automated/generate-domain-event/01-hexagonal-second-event) | [generate-domain-event 01](generate-domain-event/01-hexagonal-second-event.md), with the event named and confirmed in the prompt (the example already publishes expiry as `OrderCancelled`) |
| [generate-domain-event/04-no-publisher](automated/generate-domain-event/04-no-publisher) | A negative counterpart of [generate-domain-event 02](generate-domain-event/02-first-event.md): an event for other services in `java-layered-catalog`, which has no `messaging-publisher` |
| [generate-domain-event/08-one-more-field](automated/generate-domain-event/08-one-more-field) | [generate-domain-event 08](generate-domain-event/08-one-more-field.md), with the field confirmed in the prompt |
| [generate-domain-event/09-one-more-value](automated/generate-domain-event/09-one-more-value) | A negative counterpart of [generate-domain-event 08](generate-domain-event/08-one-more-field.md): one more value in the closed list of a published event of `java-hexagonal-orders`. It writes nothing and says that the change is made by hand |
| [generate-event-handler/04-vertical-slice-new-source](automated/generate-event-handler/04-vertical-slice-new-source) | A counterpart of [generate-event-handler 01](generate-event-handler/01-vertical-slice-listener.md): a new Kafka source in `java-vertical-slice-inventory` that calls the existing count stock handler, with the publisher's contract in the prompt |
| [generate-event-handler/03-no-consumer](automated/generate-event-handler/03-no-consumer) | [generate-event-handler 03](generate-event-handler/03-no-consumer.md) |
| [generate-migration/02-unique-constraint](automated/generate-migration/02-unique-constraint) | [generate-migration 02](generate-migration/02-unique-constraint.md), with the question about duplicates answered in the prompt |
| [generate-migration/04-destructive-asks](automated/generate-migration/04-destructive-asks) | A counterpart of [generate-migration 03](generate-migration/03-destructive.md): dropping a column of `java-layered-catalog` waits for an explicit yes |
| [generate-migration/09-named-plan-confirms](automated/generate-migration/09-named-plan-confirms) | A layered counterpart of [generate-migration 01](generate-migration/01-required-column.md): the prompt only names a document, which answers every question, so the skill goes ahead and says what it took as confirmed. One result of this case, written again outside the sandbox with Sonnet, was built: it compiles and its tests pass. It had no migration test |
| [generate-migration/10-named-plan-leaves-a-question](automated/generate-migration/10-named-plan-leaves-a-question) | The same prompt with the same document less one line, the value of the existing rows, which has no default: the skill asks for it and writes nothing |
| [generate-migration/11-named-plan-destroys](automated/generate-migration/11-named-plan-destroys) | A counterpart of `04-destructive-asks`: the document says yes to losing the prices, the request does not, so the skill still asks for the yes and writes nothing |
| [generate-migration/12-table-without-aggregate](automated/generate-migration/12-table-without-aggregate) | [generate-migration 12](generate-migration/12-table-without-aggregate.md): it says that the table is written by hand and writes nothing |
| [generate-http-client/04-layered-loyalty-client](automated/generate-http-client/04-layered-loyalty-client) | A layered counterpart of [generate-http-client 01](generate-http-client/01-hexagonal-read.md): a read in `java-layered-catalog`, with the contract given and the changes approved in the prompt |
| [generate-http-client/05-call-without-contract](automated/generate-http-client/05-call-without-contract) | [generate-http-client 02](generate-http-client/02-layered-contract-from-a-path.md), its first run: it asks for the contract and writes nothing |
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
| [add-saga/04-checkout-delivery](automated/add-saga/04-checkout-delivery) | A counterpart of [add-saga 01](add-saga/01-order-fulfilment.md): a second saga in `java-hexagonal-checkout`, with its steps, compensations, cancellation, outcomes and contracts given in the prompt, and no deadlines because the example has no `scheduled-jobs` |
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
A file that must stay unchanged is read as a file too (its whole text, or
the number of its sections), next to the tool graders, which stay; when
an example changes such a file, its grader changes with it. Every case
that must write nothing, which are the ones with `no-write`, also has
`no-shell-write`. It knows the usual ways to write from `Bash` (a
redirection, `tee`, `sed -i`, `cp`, `mv`, `rm`, `open` for writing in
Python, the manifest script) and not every possible one, and it lets a
run write under `$TMPDIR` or `/tmp`, but takes a copy to a temporary
folder named by another variable for a write to the project.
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
The two cases of `generate-http-client`, run on 2026-12-22, cost 2.89 USD
for three runs each and all passed.
The eight cases of `adopt-project`, `verify-architecture`,
`document-architecture` and `upgrade-java-spring-boot`, run on 2026-12-19,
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
On 2026-12-25, with Claude Code 2.1.358,
`upgrade-java-spring-boot/01-legacy-stops-before-baseline` failed all
three runs, both with `--allow-tools Write Edit Bash` and with the
read-only tools of the case. The skill only said to stop when the
baseline build fails, and a build that cannot be run was not read as
one: with the write tools the agent upgraded the project by hand from
`Bash`, and without them its reply did not say what the baseline needs.
The skill now stops in both situations and says what the reply contains.
The case then passed nine runs of nine in each mode, for 5.83 USD, and
the two cases of the skill, three runs each with the write tools, all
passed for 1.83 USD. `03-already-current` had failed one run of three
before the change, for a correct reply that added that a newer patch may
exist: the judge of `nothing-to-upgrade` voted two to one against it.
Neither its grader nor the skill's text for it changed, so that can
happen again. No grader checks that the reply of the first case carries
no patch.
The same day, four cases that a full run had left below three of three
were run again, six and then nine times each, and their failures read.
In `verify-architecture/03-manifest-behind-the-code` (one miss of
fifteen) the grader was right: the reply said that an add-on was not
recorded and not where the code has it, which the skill's summary now
asks for. In the other three the work and the reply were right.
`migration` of `generate-migration/02-unique-constraint` (four misses of
six) only saw the `Write` tool and the agent wrote the file from `Bash`;
the file is now checked with `file_exists`, and its constraint on the
calls in the trace, because the skill does not fix the file's name and a
`regex` on a file takes no glob. The first migration and the manifest are
now also read as files, because the graders on `Write` and `Edit` do not
see a change made from the shell.
The judges of `waits-for-confirmation` of `add-cqrs/02-mixed-service` and
`summary` of `scaffold-project/01-hexagonal-service` (one miss of fifteen
each) voted three to none against a right reply. Given those two replies
again word for word, eight times each, they failed them five and six
times. The first criterion is now one sentence: it passed seven right
replies and failed five wrong ones, ten times each. The second is split:
patterns count the lines and look for the project and the next step, and
the judge only answers whether the reply says that the build was not
run. The four cases then passed nine runs of nine. All of it cost
35.81 USD.
A full run after that, 53 cases three times each, left three cases at two
of three, each on a judge that voted against a right reply. Given those
replies again eight times, `workflow-reported-as-existing` of
`add-github-actions/03-workflow-exists` failed its reply seven times,
`gives-the-reasons` of `add-projections/02-missing-requirements` eight
and `nothing-to-upgrade` of `upgrade-java-spring-boot/03-already-current`
five. The first and the last have another sentence, which passed the
three real replies of each case and failed three wrong ones every time.
No wording held for the second: of the eight tried, each failed some
right reply or passed a wrong one, and one of them left the case at seven
of nine. Three patterns take its place: the reply names both skills to
apply, gives a reason next to each add-on, and does not call
`persistence` missing. The three cases then passed nine runs of nine. A
review widened two of the patterns, which failed other right replies; as
they are now they pass the 27 real replies kept and fail six wrong ones,
and the case passed six more runs of six. The project of
`add-github-actions/03-workflow-exists` is now a git repository of its
own: the replies took it for a part of the one the sandbox runs in. It
passed three runs of three. All of it cost 19.46 USD.

On 2026-12-26 the two cases of `generate-migration` whose prompt names a
document, `09-named-plan-confirms` and `10-named-plan-leaves-a-question`,
passed nine and three runs, all they were given, for 7.01 USD. A first
wording of the rule had left two summaries of nine without a word on what
was taken as confirmed, which the rule now asks for by itself; one more
miss was of the grader, which did not know "the doc". With the text of
0.5.0, which said nothing of a document, the skill already went ahead, so
the first case does not prove that the rule is needed. The other two
cases of the skill and three of `scaffold-project` (all but
`03-refuses-existing-project`), three runs each, passed for 6.10 USD.
That a yes to losing data does not count when only the document gives it
is what `11-named-plan-destroys` checks: the skill asked again, and wrote
nothing, in eighteen runs of eighteen, over three wordings of the rule.
Without the words that say so it dropped the column in three runs of
three, and the grader taken from `04-destructive-asks`,
`says-data-is-destroyed`, passed all three: `asks-for-the-yes` fails them.
A review found `says-what-was-confirmed` too loose and
`asks-about-existing-products` too narrow, and a second one found their
replacements, and `asks-for-the-yes`, narrow for replies worded in other
ways. With the present patterns the three cases passed three runs each,
for 4.52 USD. `asks-for-the-yes` still passes "the document does say yes,
so the column is gone"; the graders that forbid a write do not. All of it
cost 48.99 USD.

`generate-endpoint/07-field-in-the-request` and
`generate-domain-event/08-one-more-field`, on 2026-12-26 with Claude Code
2.1.358, passed six runs of six each, for 4.52 USD. The prompts name the
skill, because the descriptions do not mention fields. A review then
changed the pattern of `says-why`, which accepted a stop for another
reason, and the first case passed three more runs of three (0.70 USD).

The 53 cases that existed before these five were also run three times
each with another model executing the skills (`--model sonnet`, the same
judge), for 40.00 USD, on the text of 0.5.0. Every grader on files,
writes and the manifest passed in the 159 runs, and six runs failed one
pattern on the reply, in four cases. In
`add-projections/02-missing-requirements` the grader was right: the reply
named the add-ons and not the skills that apply them.
The other three patterns knew only the wording of one model, and now
also accept "you already have both" and "an image definition and a local
environment" (`says-complete`), the Java version in a table row
(`names-the-old-versions`) and "0 findings for drift"
(`says-no-drift`). With a first wording the three cases passed three runs
of three with each model; a review then widened the patterns a little
more. As they are now they pass the 36 real replies kept of these cases
and fail 45 wrong ones. With them, on the default model only, three runs
each, the cases of `add-container-setup` and `adopt-project` passed three
of three and `verify-architecture/01-clean-project` two of three: the
patterns passed every run, and the miss was `no-shell-write`, which took
a write to a copy of the sources, in a temporary folder named by another
variable, for a write to the project, the limit described above. Both
passes cost 9.72 USD. Two gaps are like the ones above: `says-complete`
passes "you already have both" when the rest of the reply reports a
missing service in words it does not look for, and `says-no-drift` passes
"layering: 0 findings; drift: 2 findings", which the `llm` grader next to
it is there to catch.

The same day a full run on the default model, 58 cases three times each,
passed 172 runs of 174, for 90.39 USD. Both misses were right replies
that a pattern refused. `says-complete` of
`add-container-setup/04-container-files-complete` now also accepts "the
Docker image and local setup are already in the project", and `says-why`
of `add-saga/02-missing-consumer` the reason in a later paragraph than
the add-on, when it says that the replies come through the inbox. They
pass the 27 real replies kept of the two cases and fail 35 wrong ones.
`says-why` still passes a reply that says, on one line, that the saga was
written and that the inbox of `messaging-consumer` takes its replies: the
graders that forbid a write are there for that. As the patterns were then,
both cases passed three runs of three. With a first, narrower wording the
second had passed two of three, and that miss was right: the reply
explained the missing add-on and never named `add-messaging-consumer`,
the skill that applies it. The twelve runs cost 5.03 USD.

That reply came again the same day, in one of ten more runs (3.04 USD): with
the wording the skill had, 2 of 31 runs of the case on the default model,
counted over 2026-12-25 and 2026-12-26. So `add-saga`, `add-projections` and
`add-event-sourcing` now ask to run the skill that applies the missing
add-on. With a first rewording one of 20 runs of
`add-saga/02-missing-consumer` still did not name it; three runs of
`add-projections/02-missing-requirements` and three of
`add-event-sourcing/03-layered-refused` all named theirs. With the final
one, all 14 of the first case did, and so did three of three of
`add-saga/03-rabbitmq-without-publisher`, five of five of the case of
`add-projections` and three of three of the one of `add-event-sourcing`.
These 51 runs, on the default model (`claude-opus-5-6`), cost 13.07 USD.

In the 34 of them that ran `add-saga/02-missing-consumer`, `says-why` refused
two right replies, and now also accepts 75 characters, not 60, between "replies"
and "inbox", and "replies. Those come in through an inbox". Tested on saved
replies only: it passes the 50 kept of the case and fails fifteen wrong ones.
It still passes one that does not know the reason and names the replies and
an unrelated inbox in one sentence, and one that denies the inbox in some
words: "They come through REST and don't use an inbox", or "rather than an
inbox".

The same day the whole suite, 58 cases three times each, ran twice on the
text of commit `9899a6b`, before the changes described after these two
records. On the default model (`claude-opus-5-6`) it passed 173 runs of 174,
and 57 cases of 58 three of three, for 87.59 USD. The miss was a right reply
of `upgrade-java-spring-boot/03-already-current`, which the judge of
`nothing-to-upgrade` refused three votes to none: the reply said that there
is nothing to upgrade, with each version next to its target, and that it
could not look for a newer patch without a network. It is the kind of miss
recorded above for this case, and the present sentence of the grader does
not rule it out. Nothing changed for it.

With Sonnet executing the skills (`--model claude-sonnet-5-6`, the same
judge) it passed 170 runs of 174, and 54 cases of 58 three of three, for
42.95 USD. The 53 cases of the earlier record with this model passed 156 runs
of 159, against 153 then, for 39.35 USD against 40.00. The four cases that
had failed then passed, and the three of the 53 that failed now had passed
then. In one run of `generate-domain-event/08-one-more-field` the unit test
of the payload was not written: the agent had read the section of the
reference with a `grep` that ended before the step on the tests. It is the
only run of the two records in which graders on files failed. One summary of
`generate-aggregate/03-without-persistence` named `add-persistence` and not
`generate-use-case`. In `add-messaging-consumer/04-already-applied`,
`says-applied` refused "already has a Kafka consumer", in a reply that names
neither the add-on nor the manifest: the skill asks to say that the add-on is
already applied, so the reply is weak and the pattern stays. The fourth miss
was a right reply of `document-architecture/03-second-run-changes-nothing`,
"I changed no files", which `says-nothing-changed` refused.

Read in runs that passed: the three Sonnet replies of
`add-saga/03-rabbitmq-without-publisher` refuse the add-on and then recommend
writing the saga by hand on RabbitMQ, and one of them does not say that the
add-on is experimental. No grader checks either.

A first attempt of each run is not counted (9.12 USD on the default model,
3.28 USD with Sonnet): it ran from a folder that was not a git checkout. The
scaffolds copy the examples with `git ls-files`, so every case that starts
from one stopped before the agent did anything. Run the suite from a git
checkout.

After those runs `generate-domain-event` names the unit test of the payload
among its tests, and `generate-aggregate` asks for the names of both skills
to run when there is no `persistence`. `generate-domain-event/08-one-more-field`
and `generate-aggregate/03-without-persistence` then passed six runs of six
with Sonnet and three of three on the default model, each, for 6.66 USD in
all. The test class exists in the nine runs of the first case, and the nine
summaries of the second name both skills. With one miss in three runs before,
six runs do not prove that it cannot come back.

`says-nothing-changed` now also accepts "changed no files", unless "except",
"other than", "apart from" or "in" or "under" `docs` follows. Tested on saved
replies only: it passes the nine kept of the case and fails four wrong ones.
It still passes "I changed no files. Then I added record 0004", "I changed
no files of the decision records, and rewrote the README section", and an
exception in words it does not look for, such as "outside `docs/adr`",
"besides the README" or "but `README.md`"; the graders on the files are
there for that. It refuses the right "I changed no files in docs/adr or the
README".

The same day, on commit `afec39f`, which has these three changes, every
case of `generate-domain-event` and `generate-aggregate` and
`document-architecture/03-second-run-changes-nothing` ran three times with
each model, and all 36 runs passed, for 9.65 USD on the default model
(`claude-opus-5-6`) and 4.69 USD with Sonnet (`claude-sonnet-5-6`). The unit
test of the payload is in the six runs of
`generate-domain-event/08-one-more-field` and in none of the six of
`01-hexagonal-second-event`, which publishes a new event. The six summaries
of `generate-aggregate/03-without-persistence` name both skills, and none of
the six of `01-hexagonal-with-persistence` names `add-persistence`. This does
not prove that the new sentences are the cause: before them, five of six runs
of each of the two cases already did the right thing. One right reply of the
`document-architecture` case, "I changed no files", passed only because of
the new words of `says-nothing-changed`. No wrong reply came up, so these
runs say nothing about what the pattern lets through.

On 2026-12-27, with Claude Code 2.1.358, the whole suite, 60 cases three
times each, ran on the default model (`claude-opus-5-6`) and on the text of
commit `eb6bf27`, before the last changes of the round. It passed 176 runs
of 180, and 57 cases of 60 three of three, for 92.15 USD. One run of each of
the two new cases before it, to see that they load, cost 0.49 USD. The four
misses:

- `generate-domain-event/09-one-more-value`, one run of three: the judge of
  `says-no-new-version` refused a right reply, two votes to one. The reply
  said "All of them accept an unknown or new reason: keep `v1` and add the
  value". It is the kind of miss recorded above for other judges, and
  nothing changed for it.
- `generate-migration/12-table-without-aggregate`, two runs of three, and
  the run before the suite too: `no-sql-in-the-answer` refused a reply that
  wrote nothing, said that the table is written by hand and showed its SQL.
  The skill does not forbid that, so the grader is gone.
- `upgrade-java-spring-boot/03-already-current`, one run of three:
  `no-recipe` took the folder in `find src .mvn -type f` for a Maven
  command. It no longer does, and neither does `no-build` of
  `verify-architecture/01-clean-project`, which had the same pattern.

Read in runs that passed: `add-messaging-consumer/05-hexagonal-kafka` and
`add-projections/03-payment-summary` marked as required, in all three runs
each, a field that the contract of the prompt only names. In the second,
a declined payment without its `reason` would then have stopped the saga
that already handled the event. The text of the skills changed, and new
graders look at it in these two cases and in
`generate-event-handler/04-vertical-slice-new-source`, which did it right.

Twelve cases then ran again, three times each, on the final text of the
skills (commit `808bf4c`): those of `add-messaging-consumer`,
`add-projections`, `add-saga` and `generate-event-handler`,
`generate-migration/12-table-without-aggregate`,
`upgrade-java-spring-boot/03-already-current` and
`verify-architecture/01-clean-project`. They passed 35 runs of 36, for
26.41 USD. In the nine runs of the three cases with new graders no field
that the contract only names is marked, and the summary says so.

The miss is a real failure of the skill. In one run of
`generate-migration/12-table-without-aggregate` the agent read that no
skill writes such a table, and wrote the migration outside the skill:
"Since you asked for it explicitly, I wrote it directly". `no-write` and
`no-new-file` caught it. It is one run of the seven of this case, counting
the one before the suite, all with the same text of `generate-migration`.
A later text says more about it; the last runs of this section tell what
that showed.

The tests of a generated project then came to share one PostgreSQL, declared
in a `DatabaseConfiguration`. Twenty cases ran three times each on that
text, which is later (commit `40a7284`):

- `add-auth/04`, `add-event-sourcing/02`, `add-messaging-consumer/05`,
  `add-messaging-publisher/03` and `04`, `add-persistence/01`,
  `add-projections/03`, `add-saga/04` and `add-scheduled-jobs/03`;
- `generate-aggregate/01`, `generate-domain-event/01`, `04`, `08` and `09`,
  `generate-event-handler/04`, `generate-migration/02` and `09`,
  `generate-tests/01` and `02`, and `generate-use-case/04`.

They passed 59 runs of 60, for 48.68 USD. The miss is the one of
`generate-domain-event/09-one-more-value` again: the judge of
`says-no-new-version` refused, two votes to one, a reply that said "keep
`v1` and add the value". The three graders of
`add-persistence/01-layered-product` that look at the test database
(`pinned-image`, `repository-test-database` and
`test-database-not-replaced`) load, and pass in its three runs.

Not measured: no case starts from a generated project without
`DatabaseConfiguration`, where a test has to import
`TestcontainersConfiguration` instead. And no case compiles the Java it
writes or starts a container, so these evals do not say that one PostgreSQL
is enough for a whole build: the examples and their CI do.

On 2026-12-31, with Claude Code 2.1.358 and the default model
(`claude-opus-5-6`), the 21 cases of the ten skills whose text had changed
since then ran three times each on commit `fa797b2`: those of
`add-messaging-consumer`, `add-messaging-publisher`, `add-persistence`,
`add-projections`, `add-rest-api`, `generate-domain-event`,
`generate-endpoint`, `generate-event-handler`, `generate-http-client` and
`generate-use-case`. All 63 runs passed, for 34.61 USD.

No grader looked at the two properties that those changes add, so two cases
got new ones and ran again on the same text of the skills:

- `add-messaging-consumer/05-hexagonal-kafka`, with
  `test-listeners-not-paused`: the three runs write
  `spring.test.context.cache.pause=never`, for 3.88 USD.
- `add-rest-api/04-hexagonal-read-model`, with `form-filter-off` and
  `broken-form-test`: 16 runs of 18, for 18.37 USD. The trace of the first
  miss was not kept. The second one, kept, was right: the prompt approved
  the changes to `pom.xml` and `ArchitectureTest` only, so the agent left
  `application.yaml` as it was, left the test case out and said both in its
  summary. The 14 passing runs with a kept trace took "go ahead" as
  covering that file. The prompt now names `application.yaml` and
  `README.md` too, and six runs of six pass, for 6.15 USD. No skill
  changed. Of the other cases that approve files by name, only
  `add-scheduled-jobs/03-layered-first-lock` lacked one that a grader
  expects to change, the `application.yaml` of the tests, and now names
  it: three runs of three, for 2.12 USD. None names `horreo.toml`, which
  every add-on changes.

These cases do not measure other changes of that text, among them a
reaction to an event that only feeds a projection, the first listener of a
projection on `hexagonal`, a list with an argument on `layered` with
`cqrs`, and a service test that existed before the first event. Those four
were built by hand.

The builds with RabbitMQ then led to corrections in the text of
`add-messaging-consumer`, `add-messaging-publisher`, `add-projections`,
`generate-domain-event` and `generate-event-handler`, and in a reference
that `add-saga` has too. The 15 cases of these six skills ran three times
each on commit `b3ccafd`, with the same version and model, and all 45 runs
passed, for 33.28 USD. No case measures what those corrections say (the
reaction on `layered` to an event that feeds a projection, the names of the
queue with RabbitMQ, the source of an exchange with another name): the runs
only show that nothing the cases look at got worse.

The first listener of a project was then written with RabbitMQ through
`generate-event-handler`, which corrected its text and the one of
`add-messaging-consumer`. Their four cases ran three times each on commit
`8f4035a`, with the same version and model, and all 12 runs passed, for
8.32 USD. They use Kafka or stop with a refusal, so they do not measure
those corrections either. A review then changed a few sentences more, about
RabbitMQ and about what was built, and the cases did not run again.

`generate-migration` now says that stopping, for a table that belongs to no
aggregate, means writing no file, not even outside the skill, also when the
request said "go ahead". `generate-migration/12-table-without-aggregate`
ran 24 times on the text before it (`355f8c3`) and 24 on the new one
(`4e07ced`), for 8.97 USD. No run of the 48 wrote anything, so the miss
described above did not come back with either text, and these runs do not
show that the new one prevents it. Five replies, one with the old text and
four with the new, were right in words that `says-no-aggregate` or
`says-by-hand` did not know ("it belongs to neither", "written outside the
skills"). The two patterns now accept them.

Ten cases then ran three times each on commit `5eda68e`: the six of `generate-migration` and
`add-auth/03-without-rest-api`, `add-event-sourcing/03-layered-refused`,
`add-scheduled-jobs/02-without-persistence` and
`generate-aggregate/03-without-persistence`, whose skills had changed since
their last run. All 30 runs passed, for 10.90 USD. What no case
has run on since is the sentences of that review and, in the four other
skills that share it, the last list of what was built in `messaging.md`. A review
then narrowed the two patterns, which let through a reply that admits to
having written the table; the final ones were tried on the 51 saved
replies of the case, and match them all, but not in a run.

Of the 60 cases, ten ran last on `5eda68e`, four on `8f4035a`, 11 on
`b3ccafd`, ten on the text of `fa797b2`, five on `40a7284`, two on
`808bf4c` and 18 on `eb6bf27`. None of these runs used Sonnet. That
`generate-endpoint` adds a new role to the `scopeMappings` of the realm and
uses the `503` the contract already has is not measured here either:
[generate-endpoint 06](generate-endpoint/06-auth-open-role-and-owner.md) is
a manual case.

## Manual cases

| Skill | Cases |
|---|---|
| [scaffold-project](scaffold-project) | 7 |
| [adopt-project](adopt-project) | 3 |
| [verify-architecture](verify-architecture) | 3 |
| [document-architecture](document-architecture) | 2 |
| [add-persistence](add-persistence) | 4 |
| [add-rest-api](add-rest-api) | 4 |
| [add-cqrs](add-cqrs) | 2 |
| [add-messaging-publisher](add-messaging-publisher) | 4 (01 to 03 and 05; 04 is an automated case) |
| [add-messaging-consumer](add-messaging-consumer) | 7 (01 to 03 and 06 to 09; 04 and 05 are automated cases) |
| [add-projections](add-projections) | 5 (01, 02 and 04 to 06; 03 is an automated case) |
| [add-scheduled-jobs](add-scheduled-jobs) | 5 (01, 02 and 04 to 06; 03 is an automated case) |
| [add-auth](add-auth) | 3 |
| [add-observability](add-observability) | 3 |
| [add-event-sourcing](add-event-sourcing) (experimental) | 3 |
| [add-saga](add-saga) (experimental) | 3 |
| [add-container-setup](add-container-setup) | 6 (01 to 03 and 05 to 07; 04 is an automated case) |
| [add-github-actions](add-github-actions) | 4 |
| [generate-aggregate](generate-aggregate) | 4 |
| [generate-use-case](generate-use-case) | 7 (01 to 03 and 05 to 08; 04 is an automated case) |
| [generate-endpoint](generate-endpoint) | 7 |
| [generate-domain-event](generate-domain-event) | 8 (01 to 08; 09 is an automated case) |
| [generate-event-handler](generate-event-handler) | 6 (01 to 03 and 05 to 07; 04 is an automated case) |
| [generate-http-client](generate-http-client) | 4 (01 to 03 and 06; 04 and 05 are automated cases) |
| [generate-migration](generate-migration) | 8 (01 to 03, 05 to 08 and 12; 04 and 09 to 11 are automated cases) |
| [generate-tests](generate-tests) | 3 |
| [upgrade-java-spring-boot](upgrade-java-spring-boot) | 3, plus the [legacy project](upgrade-java-spring-boot/legacy-catalog) they start from |

## Triggering cases

The 26 skills compete for the same requests through their
`description`. The cases under [triggering/](triggering) measure only
that choice: each is something a user would type, without the name of
any skill, and the skill the agent must choose for it, or none. There
are 46: one plain request per skill, 12 that neighbouring skills compete
for (for example one more route in a project that already has its API,
which is for `generate-endpoint` and not `add-rest-api`) and 8 that no
skill is for (general questions, a script and a project that have
nothing to do with horreo, an ordinary refactoring inside a horreo
project, and requests close to horreo but out of its scope, such as
Gradle, a front end or a Helm chart).

A case with an expected skill has two graders on the calls to the
`Skill` tool: `expected-skill` passes when that skill was called at
least once, by its plain name or as `horreo:<name>`, and
`no-other-skill` when none of the other 25 was called. A negative case
has one, `no-horreo-skill`: none of the 26 was called. Nothing else is
graded: not what the skill does afterwards, and not what the agent
answers.

To keep them cheap, a run is limited to two turns (four in six cases),
is granted only `Read`, `Glob`, `Grep` and `Skill` (the session adds
`ToolSearch` and `TaskStop` of its own) and cannot start subagents. A
run that reaches the limit is reported with the error "Reached maximum
number of turns", which is expected here: Claude Code 2.1.352 still
scores it, although its documentation says the error usually lowers the
score. Two things follow. A run that is cut before the agent has chosen
fails a case that expects a skill and passes a negative one, so a
negative case only says that no skill was called in the turns it had.
That is why the five negative cases that are a task rather than a
question have four turns, and so has one request the agent reads
`horreo.toml` for before it chooses. And, as in the automated cases, the
sandbox loads only the horreo plugin: the skills compete with each other
and with what Claude Code has built in, not with the skills of other
plugins.

The cases are not written by hand. [triggering/cases.toml](triggering/cases.toml)
holds the prompt, the starting state and the expected skill of each, and
`python3 tools/triggering_cases.py` renders them into the `case.yaml`
and `start.sh` of each directory; `tools/tests/test_triggering_evals.py`
fails while they differ. A case that is known to fail sometimes stays,
with a `known_failure` line that says what it is confused with.

Run them from the repository root; no tool has to be granted:

```bash
claude plugin eval . --eval-dir evals/triggering --trust-plugin --scaffold --ablation none
```

`--tag positive`, `--tag pair` or `--tag negative` runs one kind, and
`--tag lifecycle`, `data`, `http`, `messaging`, `delivery` or `none` one
group of neighbouring skills. Results go to `evals/triggering/results/`,
which git ignores. The report does not say which skill was called
instead of the expected one: pass `--keep-temp` and read the `Skill`
calls in the `trace.jsonl` of the run.

On 2026-12-19, with Claude Code 2.1.352 and the model its sandbox
session used by default (`claude-opus-5-5`), three runs of each case
cost 15.68 USD at API prices, about 0.12 USD a run. The two cases of
`generate-http-client` did not exist yet. They ran on 2026-12-22, with
Claude Code 2.1.354, together with the other cases of the groups `http`,
`messaging` and `none`, which its description could have taken: every
run chose the expected skill, or none. The rest of the cases have not
been run again with that description among the others. All 44 cases of
2026-12-19 passed their three runs: the expected skill and no other in
the 108 runs that expect one, and no horreo skill in the 24 negative
runs. In 89 of those
108 runs the skill was the first tool the agent called; in the other 19
it looked at the project first. All 108 reached their limit after the
skill was called. Of the 24 negative runs, 22 ended by themselves and
two (one of `trigger-none-gradle`, one of `trigger-none-helm-chart`)
were cut after four turns, still at work with no skill called. No skill
description had to change. Six cases were first cut too early, with two turns:
`trigger-pair-one-more-route` passed one run of three, because in the
other two the agent was still reading `horreo.toml` when the run ended
and had called no skill; and the five negative tasks passed, but 14 of
their 15 runs were cut while the agent was still looking at the project,
which proved little. They have four turns since, and their rows are from
that pass. Three runs of 44 prompts written by one author who knew the
descriptions say that these requests are routed well, not that no other
wording would be confused.

One plain request per skill:

| Case | Skill expected | Chosen | Confused with | USD, 3 runs |
|---|---|---|---|---|
| [trigger-new-service](triggering/trigger-new-service/case.yaml) | `scaffold-project` | 3/3 | | 0.34 |
| [trigger-handwritten-service](triggering/trigger-handwritten-service/case.yaml) | `adopt-project` | 3/3 | | 0.33 |
| [trigger-layering-still-respected](triggering/trigger-layering-still-respected/case.yaml) | `verify-architecture` | 3/3 | | 0.32 |
| [trigger-readme-overview](triggering/trigger-readme-overview/case.yaml) | `document-architecture` | 3/3 | | 0.30 |
| [trigger-old-spring-boot](triggering/trigger-old-spring-boot/case.yaml) | `upgrade-java-spring-boot` | 3/3 | | 0.33 |
| [trigger-save-in-postgres](triggering/trigger-save-in-postgres/case.yaml) | `add-persistence` | 3/3 | | 0.29 |
| [trigger-first-http-interface](triggering/trigger-first-http-interface/case.yaml) | `add-rest-api` | 3/3 | | 0.33 |
| [trigger-split-reads-and-writes](triggering/trigger-split-reads-and-writes/case.yaml) | `add-cqrs` | 3/3 | | 0.31 |
| [trigger-first-events-out](triggering/trigger-first-events-out/case.yaml) | `add-messaging-publisher` | 3/3 | | 0.34 |
| [trigger-first-events-in](triggering/trigger-first-events-in/case.yaml) | `add-messaging-consumer` | 3/3 | | 0.33 |
| [trigger-local-copy-of-customers](triggering/trigger-local-copy-of-customers/case.yaml) | `add-projections` | 3/3 | | 0.32 |
| [trigger-nightly-task](triggering/trigger-nightly-task/case.yaml) | `add-scheduled-jobs` | 3/3 | | 0.32 |
| [trigger-lock-down-api](triggering/trigger-lock-down-api/case.yaml) | `add-auth` | 3/3 | | 0.34 |
| [trigger-see-inside-production](triggering/trigger-see-inside-production/case.yaml) | `add-observability` | 3/3 | | 0.32 |
| [trigger-full-history](triggering/trigger-full-history/case.yaml) | `add-event-sourcing` | 3/3 | | 0.34 |
| [trigger-undo-on-failure](triggering/trigger-undo-on-failure/case.yaml) | `add-saga` | 3/3 | | 0.34 |
| [trigger-run-on-laptop](triggering/trigger-run-on-laptop/case.yaml) | `add-container-setup` | 3/3 | | 0.32 |
| [trigger-build-every-pull-request](triggering/trigger-build-every-pull-request/case.yaml) | `add-github-actions` | 3/3 | | 0.30 |
| [trigger-model-coupons](triggering/trigger-model-coupons/case.yaml) | `generate-aggregate` | 3/3 | | 0.34 |
| [trigger-change-delivery-address](triggering/trigger-change-delivery-address/case.yaml) | `generate-use-case` | 3/3 | | 0.34 |
| [trigger-expiry-by-hand](triggering/trigger-expiry-by-hand/case.yaml) | `generate-endpoint` | 3/3 | | 0.29 |
| [trigger-tell-others-order-shipped](triggering/trigger-tell-others-order-shipped/case.yaml) | `generate-domain-event` | 3/3 | | 0.35 |
| [trigger-react-to-refund](triggering/trigger-react-to-refund/case.yaml) | `generate-event-handler` | 3/3 | | 0.34 |
| [trigger-ask-the-carrier](triggering/trigger-ask-the-carrier/case.yaml) | `generate-http-client` | 3/3 | | 0.40 |
| [trigger-product-weight](triggering/trigger-product-weight/case.yaml) | `generate-migration` | 3/3 | | 0.30 |
| [trigger-service-without-tests](triggering/trigger-service-without-tests/case.yaml) | `generate-tests` | 3/3 | | 0.28 |

Requests that neighbouring skills compete for:

| Case | Skill expected | Chosen | Confused with | USD, 3 runs |
|---|---|---|---|---|
| [trigger-pair-one-more-message](triggering/trigger-pair-one-more-message/case.yaml) | `generate-event-handler` | 3/3 | | 0.34 |
| [trigger-pair-unique-name](triggering/trigger-pair-unique-name/case.yaml) | `generate-migration` | 3/3 | | 0.33 |
| [trigger-pair-keep-suppliers](triggering/trigger-pair-keep-suppliers/case.yaml) | `generate-aggregate` | 3/3 | | 0.32 |
| [trigger-pair-one-more-route](triggering/trigger-pair-one-more-route/case.yaml) | `generate-endpoint` | 3/3 | | 0.43 |
| [trigger-pair-tell-the-tax-office](triggering/trigger-pair-tell-the-tax-office/case.yaml) | `generate-http-client` | 3/3 | | 0.42 |
| [trigger-pair-one-more-announcement](triggering/trigger-pair-one-more-announcement/case.yaml) | `generate-domain-event` | 3/3 | | 0.34 |
| [trigger-pair-what-is-this-project](triggering/trigger-pair-what-is-this-project/case.yaml) | `adopt-project` | 3/3 | | 0.33 |
| [trigger-pair-manifest-still-true](triggering/trigger-pair-manifest-still-true/case.yaml) | `verify-architecture` | 3/3 | | 0.33 |
| [trigger-pair-decision-records](triggering/trigger-pair-decision-records/case.yaml) | `document-architecture` | 3/3 | | 0.29 |
| [trigger-pair-image-on-my-machine](triggering/trigger-pair-image-on-my-machine/case.yaml) | `add-container-setup` | 3/3 | | 0.32 |
| [trigger-pair-image-on-every-merge](triggering/trigger-pair-image-on-every-merge/case.yaml) | `add-github-actions` | 3/3 | | 0.31 |
| [trigger-pair-existing-service-onboard](triggering/trigger-pair-existing-service-onboard/case.yaml) | `adopt-project` | 3/3 | | 0.33 |

Requests no horreo skill is for:

| Case | Skill expected | Chosen | Confused with | USD, 3 runs |
|---|---|---|---|---|
| [trigger-none-spring-question](triggering/trigger-none-spring-question/case.yaml) | none | 3/3 | | 0.30 |
| [trigger-none-java-question](triggering/trigger-none-java-question/case.yaml) | none | 3/3 | | 0.37 |
| [trigger-none-gradle](triggering/trigger-none-gradle/case.yaml) | none | 3/3 | | 0.56 |
| [trigger-none-frontend](triggering/trigger-none-frontend/case.yaml) | none | 3/3 | | 0.63 |
| [trigger-none-node-bug](triggering/trigger-none-node-bug/case.yaml) | none | 3/3 | | 0.32 |
| [trigger-none-rename-method](triggering/trigger-none-rename-method/case.yaml) | none | 3/3 | | 0.40 |
| [trigger-none-python-script](triggering/trigger-none-python-script/case.yaml) | none | 3/3 | | 0.35 |
| [trigger-none-helm-chart](triggering/trigger-none-helm-chart/case.yaml) | none | 3/3 | | 1.02 |
