# Evals

Test cases for each skill, used for manual regression and to show what
"working" means. Each case states the prompt, the starting state, the
expected result and a checklist that can be verified by running commands.

To run a case: start an agent with the skill installed, in the starting
state described, give it the prompt, and go through the checklist.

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
