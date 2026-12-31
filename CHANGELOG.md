# Changelog

All notable changes to horreo are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
uses [Semantic Versioning](https://semver.org/spec/v2.0.0.html). The
version at the top must match `plugins/horreo/.claude-plugin/plugin.json`;
`tools/tests/test_release.py` checks it.

## [Unreleased]

## [0.7.0] - 2027-01-01

### Added

- `add-auth` and `add-container-setup` say what to change by hand when
  several services of a repository share one Keycloak realm: the names of
  the realm and of its client, the roles, the users and one audience
  mapper for each service. The skills still write one realm for each
  project. The realm, its client and the mappers were tried in the tests
  of one service; nothing of it was run in compose. An existing project
  changes nothing.
- `add-persistence` says that the error of a broken constraint carries the
  values of the row, that Hibernate writes it in the log, and which
  property of the driver leaves it out of the log of the application. The
  log of PostgreSQL keeps it. The configuration that the skill writes is
  the same: a project that stores personal data adds the property by hand.
- `generate-use-case` and `generate-endpoint` on `hexagonal` without
  `cqrs`: a list with a required argument, a list in pages with optional
  filters, and a removal that no rule refuses. They were built with the
  `ports-and-adapters` naming, without `auth`. An existing project does
  not change.
- `generate-migration` on `hexagonal` without `cqrs`: an optional column,
  an index and a `check` of its own.
- `generate-use-case` says how a service of `layered` and a handler of
  `vertical-slice` take a value of the configuration, as it did for
  `hexagonal`. Both were built without `cqrs`.
- `generate-endpoint` on `layered` with `cqrs` and `auth`: a creation
  with two `409`, one of them with a `type` and a field of its own; a
  read of one resource; a `PUT` that only the owner can use; a removal
  with a role; and an open list in pages with a required filter. The
  reference says how a controller calls the command service and the query
  service. The use cases behind them were built through
  `generate-use-case`. An existing project does not change.

### Changed

- `add-persistence` starts one PostgreSQL for all the tests of a build,
  with a database of its own for each application context, instead of one
  container for each. A new class, `DatabaseConfiguration`, has it, and
  every `@DataJpaTest` that the skills write imports that class: such a
  test no longer starts the broker, which it does not use.
  `TestcontainersConfiguration` imports it and keeps the broker and the
  other containers for the tests that start the whole application. The
  file `src/test/resources/config/application.yaml` sets
  `spring.test.database.replace: none`. In a `vertical-slice` project with
  `cqrs`, Kafka and 55 tests, the containers of the tests went from 6.0
  to 1.6 GB and the build took about half the time (three builds of each
  on one machine). The seven examples use it, with the same tests. The
  `ScratchSchema` that `generate-migration` writes takes a
  `JdbcConnectionDetails` instead of the container. An existing project
  keeps working and nothing migrates it: in a project without
  `DatabaseConfiguration` the generators import
  `TestcontainersConfiguration` in their tests, as before. To move one by
  hand, follow *A project from before `DatabaseConfiguration`* in section
  4 of the skill's reference.
- `add-scheduled-jobs` says what to create when the add-on is applied
  with no jobs yet (the lock, its table and the architecture rules) and
  what waits for the first one. Built on `hexagonal` with `persistence`:
  with no jobs, and then the first. An existing project does not change.
- `add-scheduled-jobs` names a limit of the formula for `lockAtMostFor`:
  when one call to another system may take minutes, the lock can come to
  hours, and an instance that dies in the middle of a run leaves the job
  stopped until it expires. The jobs it writes do not change.
- `generate-domain-event` still stops at an event that exists, except to
  add one more field, and now says what to do with two other changes: one
  more value in a closed list and a second operation that publishes the
  same event are made by hand. One more value does not need a new version
  if the services that receive the event accept it. The skill used to call
  any other change a new version, while `add-saga` adds its reasons
  without one.
- `generate-domain-event` says that the guarantee of the outbox counts on
  the change being stored in the same database: with the model in another
  store, a commit that fails can lose the event. A project whose model is
  not in the database of the outbox should check it.
- `generate-domain-event` on `vertical-slice` says where the publishing
  test goes when the feature has a handler and no entry point yet: in the
  package of the feature, calling the handler. Built with Kafka and
  `cqrs`; the test passed unchanged once the feature had its endpoint. An
  existing project changes nothing.
- `generate-domain-event` also looks in the `summary` and the
  descriptions of the other messages of `asyncapi.yaml` for what a new
  event makes false. A project that has added events should read those
  sentences once.
- `add-rest-api` and the page about invalid values that it shares with
  `generate-aggregate` and `generate-endpoint` say that a class of the
  model whose value comes only from the configuration of the service does
  not raise `InvalidValueException`: a wrong setting would be answered
  `400`, as if it were the client's fault. Text only. An existing project
  that changed such a class should put `IllegalArgumentException` back in
  it.
- `scaffold-project` no longer asks for a build of every module when the
  only change in the parent POM is the line of the new one: it builds the
  new module and runs `validate` from the parent's folder. Any other
  change of the parent keeps both builds, before and after. An existing
  project changes nothing.
- `add-auth` uses the response that the contract already has for the
  `503` of a token that cannot be checked, whatever its name, and does not
  add a second one. An existing project changes nothing.
- `generate-migration` says that it does not write a table that belongs to
  no aggregate and no add-on, such as a list of ids to remember: that
  table is written by hand. Before, it sometimes wrote it and sometimes
  refused. It writes no file in that run, not even outside the skill, also
  when the request says to go ahead; the user can then ask for it without
  the skill.
- `generate-use-case` says that a list in pages over a projection of
  `add-projections` is not built. It said that such a list worked on every
  base, whatever was listed.
- `generate-endpoint` adds a new role also to the `scopeMappings` of the
  realm file, when it has them, and uses the `503` that the contract
  already has for a token that cannot be checked, whatever its name.
- `add-messaging-consumer`, `generate-event-handler` and `add-projections`
  take a `layered` project with `cqrs` and Kafka from nothing to consume
  to its first listener, whether or not it publishes: the add-on applied
  empty, then the listener, written by `generate-event-handler` or by the
  first projection. `add-messaging-publisher` with no events yet was built
  there too. An existing project changes nothing.
- `add-projections` says what to create when there is no projection yet:
  on `layered` one package and the rules, on `vertical-slice` only the
  rule. On `layered` it also says what the listener of a source that
  nothing reads needs, and how to test a projection that no query reads by
  its id. Its `SKILL.md` covers the add-on applied with no projection and
  the first one added later: it is not a second application.
- `add-projections` names two limits: one event changes one row, so a list
  inside an event is not covered; and a change published by an instance
  whose clock is behind counts as older. The code it writes is the same.
- `add-messaging-publisher` on `vertical-slice` says where the test of the
  first event goes when the feature has no endpoint yet.

### Fixed

- `add-cqrs` said that on `layered` a repository may return the views of
  `service.query`. It may not: the base's
  `layers_are_only_accessed_from_the_layer_above` fails. The repository
  returns the model object or a record of its own package, and the query
  service maps it to the view. On `vertical-slice` a repository may return
  a view declared in a feature only when it is in that same feature; one
  in `shared.<concept>` returns the entity or a record of its own, and the
  handler maps it. A project whose build passes has nothing to change.
- `add-scheduled-jobs` both sent one more job to its reference and stopped
  because the add-on was applied. One more job, or the first one of a
  project that has none, is not a second application: it follows the
  reference, and the manifest does not change.
- `generate-domain-event` no longer says that on `layered` the model never
  changes for an event: when an operation publishes only sometimes, the
  model says whether it changed something, as on `vertical-slice`. That
  was not built on `layered`.
- `add-rest-api`: a request with parameters that Tomcat cannot read, such
  as `?text=%FF%FE` or a form over the size limit, is answered with a
  problem detail that keeps its status (`400` or `413`). It was the JSON
  of Spring Boot, with an `ERROR` and its stack trace in the log for each
  request, which anybody could cause on an open path: with `auth` and
  `observability`, `/actuator/health?x=%FF%FE` needs no token.
  `ProblemDetailsHandler` has one more method and the project one more
  test, with a real server and no container, also when the API has no
  operation yet. Built on `layered` and in a `modular-monolith` with a
  layered module, without other add-ons, where the two cases of the test
  about parameters fail without the method, and in the six examples with
  an API. A path that cannot be decoded (`/products/%FF%FE`) is still
  answered with the `400` page of Tomcat, in HTML. An existing project
  does not change; it gets the same by copying, from section 4 of the
  skill's reference, the method `unreadableParameters` with its two
  imports (`InvalidParameterException`, `HttpStatusCode`) into its
  `ProblemDetailsHandler`, in a `modular-monolith` only into the one in
  `shared.web`, and `UnreadableParametersTest` into the test package of
  that class. That test also needs the method of the next entry (without
  it, it does not compile) and, for its case of a form in a `PUT`, the
  property `spring.mvc.formcontent.filter.enabled: false`, which has its
  own entry below. Tried with Spring Boot 4.2.0, which brings
  Tomcat 11.0.27: the exception does not exist in Tomcat 10.
- `add-rest-api`: three kinds of `multipart` request that Tomcat cannot
  read are answered `400` with a problem detail. They were a `500` with
  the JSON of Spring Boot, and an `ERROR` and its stack trace in the log
  for each request, also in an API that takes no files; with `auth` and
  `observability`, a `POST` to `/actuator/health` needs no token to cause
  it. The new method `unreadableMultipart` covers them: no `boundary`, a
  body that ends without its closing boundary, and a file name with the
  character U+0000. Other broken bodies, such as one with a `boundary` of
  5000 characters, are still a `500`. When the server cannot write in the
  folder for the uploads, the answer is still a `500` with its `ERROR`,
  and a file over the size limit is still a `413`. Built on `layered` and
  in a `modular-monolith` with a layered module, without other add-ons,
  where the three new cases that send a request in
  `UnreadableParametersTest` fail without the method, and in the six
  examples with an API, with Spring Boot 4.2.0 and Tomcat 11.0.27. An
  existing project does not change; it gets the same by copying, from
  section 4 of the skill's reference, the method with its four imports
  (`FileUploadException`, `InvalidFileNameException`,
  `MalformedStreamException`, `MultipartException`) into the same
  `ProblemDetailsHandler` as `unreadableParameters`. The test is the one
  of the previous entry, `UnreadableParametersTest`, and needs both
  methods and that property. In a project that takes files, those three requests are now a
  `400` that leaves nothing in the log; a correct upload does not change
  (tried with one operation of the contract, on `layered`).
- The realm that `add-auth` writes no longer makes Keycloak log a `WARN`
  about `Full scope allowed` for each token: the client has
  `fullScopeAllowed: false` and `scopeMappings` lists the roles it may put
  in a token. Run on the modular monolith example. In a new project, a
  role added to the realm later goes in `scopeMappings` too, or its
  operations answer `403`. An existing project keeps working with its
  warnings; to remove them, add both to its realm file, with all its roles.
- `generate-migration` says what a new value of a stored enum does
  outside the database. The build passed, and reading a row with that
  value through the API answered `500`, and so did a list with one such
  row, because the `enum` of `openapi.yaml` did not have it. The skill
  now translates the value if the user has said which one of the
  contract stands for it, and otherwise its summary names the documents
  that lack it, `asyncapi.yaml` too, and says that those reads fail. A
  project that added a value to a stored enum should compare the enum
  with both documents.
- `generate-endpoint` says what to do when a query parameter accepts only
  some values of an enum of the model. The operation accepted the others
  too, with a green build; a `pattern` next to the `enum` refuses them, and
  a web test sends one. Look for `enum` parameters in the contract that
  list fewer values than the model.
- `add-messaging-publisher`, with Kafka, applied after `scheduled-jobs`
  left the build red on `hexagonal` and `layered`: the outbox relay broke
  the rule `scheduling_is_only_used_by_jobs`. The skill now adds the
  relay's package to that rule.
- `generate-domain-event`, `generate-event-handler`,
  `add-messaging-publisher`, `add-messaging-consumer`, `add-projections`
  and `add-saga` look for the producer listener of Kafka by its type and
  not by the name `kafkaProducerListener`, so a project that has one under
  another name does not get a second one.
- `add-messaging-consumer` said that every outage of the database shows as
  `CannotCreateTransactionException`: one shorter than the timeout of the
  connection pool does not, and spends an attempt of the event it caught
  halfway. It also said that an event too slow for a time limit of the
  database always looks like a cut session. The error handler does not
  change.
- `add-messaging-consumer` asks for the `package-info.java` of
  `messaging` on `layered`, and of `shared.messaging` on `vertical-slice`,
  in a project that does not publish.
- `generate-endpoint` no longer sends as `null` a field of an error that
  has no value, which its schema does not allow: the handler leaves it
  out. Look at each `setProperty` of `ProblemDetailsHandler` whose value
  may be missing.
- `generate-endpoint` says that the generated method takes the required
  parameters first, then a required body, and the optional parameters
  last. It said that they follow the order of the contract with the body
  at the end, and with parameters of the same type a method written that
  way compiles with the values swapped.
- `add-messaging-consumer`, `generate-event-handler`, `add-projections`
  and `add-saga` refuse an event without a field that its contract
  requires, also when the field is of an object type (`UUID`, `String`,
  `Instant`, a list, a nested record) and also when it comes as `null`.
  Until now only a primitive was refused, and the id that a saga reads:
  any other field was read as `null`, and the event could count as handled
  with nothing done or with the `null` stored, and no line in the log. The
  payload record marks each such field with `@JsonSetter(nulls =
  Nulls.FAIL)`, and gets a test. The event ends in the dead letters as an
  `InvalidEventException` that names the field: at the first attempt with
  Kafka, after the retries with RabbitMQ. A field that the contract does
  not require, or that may be `null`, is read as before. A contract that
  only names its fields requires none of them: they are not marked, and the
  summary names them. An event that the project already handles gets no new
  mark when a projection or another reader is added to it: a field added
  for it may be missing, and the summary says so. An existing
  project does not change by itself: copy the annotation and the test from
  *A field that the contract requires* in `java/messaging.md` to each
  payload record that a listener reads, and mark only what the contract
  has in `required` and does not allow to be `null`. Look first at what
  the publisher really sends: an event without the field that is handled
  today goes to the dead letters afterwards. A sample event in a test may
  lack one too. The listener of `add-saga` no longer checks the id by
  hand, because `OrderReferenceV1` has the annotation: an event without
  the id ends as before, and only the message of the exception changes.
- `add-rest-api`: a `PUT`, a `PATCH` or a `DELETE` with a form that cannot
  be decoded (`a=%zz`) was a `500` with an `ERROR` and its stack trace, on
  any path and, with `auth`, without a token. Spring Boot reads that form
  in a filter, before the security and before `ProblemDetailsHandler`. The
  skill now turns the filter off
  (`spring.mvc.formcontent.filter.enabled: false`), unless the contract,
  or a controller that the project already has, has one of those
  operations that takes a form: without the filter, a correct form in a
  `PUT` went from `200` to `400`. `generate-endpoint` says to remove the
  property when it adds such an operation. The request now gets
  what any other of the wrong type gets: `401` without a token, `415` with
  one. `UnreadableParametersTest` has one more case, which fails with the
  filter on, and the six examples with an API have both. An existing
  project does not change; if no `PUT`, `PATCH` or `DELETE` of it takes a
  form, copy the property to its `application.yaml` and the case, with the
  `PUT` route of `Echo`, to its test.
- `add-messaging-consumer`, with Kafka, writes
  `spring.test.context.cache.pause=never` in
  `src/test/resources/spring.properties`. Spring stops the listeners of a
  test context while another one is in use. A listener stopped while it
  joins its group can get no partition for 45 seconds after it starts
  again, and a test that waits 30 fails now and then. Seen with three
  listeners in one group: 6 of 69 contexts waited between 35 and 45
  seconds, and none of 72 with the property. The two examples that consume
  from Kafka have it. An existing project does not change; it gets the
  same by adding that line to that file, unless its test contexts share
  one broker.
- `generate-event-handler` stopped at an event that only feeds a
  projection, as if it were already handled, while its reference said how
  to go on. It now goes on, and says that a use case that refuses the
  event keeps it out of the projection too. Built on `hexagonal` with
  Kafka and `cqrs`. An existing project changes nothing.
- `generate-http-client` gives a second reason to put the values in the
  template of the address and not to join them to it: the template is the
  `uri` tag of the metrics, and after a hundred different ones Spring Boot
  stops measuring the new ones. The code it writes already used the
  template. In an existing project, look for a `uri(…)` with a `+` in it.
- `add-projections` on `hexagonal` says where each piece goes when the
  listener of the projection is the first one that reads its source, as it
  did for `layered`. Built with Kafka and `cqrs`, in a project that
  already published. An existing project changes nothing.
- `generate-use-case` and `generate-endpoint` on `layered` with `cqrs`: a
  list with a required argument that is not in pages and, with `auth`, its
  endpoint, which answers an array. Built in a project with a Kafka
  consumer. The texts now ask for the test of an argument that matches
  nothing, and of a request without the parameter. An existing project
  does not change.
- `generate-domain-event` on `layered`: the first event of a service whose
  test existed before it, and a `send` channel next to a `receive` one in
  `asyncapi.yaml`. Built with Kafka and `cqrs`. The text named only the
  publisher as what such a test needs: when the service also takes its
  `Clock` with the event, every test of the class failed until the test had
  a clock too, and the text now says so. A project whose build passes has
  nothing to change.
- `generate-event-handler` on `layered` says what happens when an event
  that already feeds a projection gets a reaction, as it did on
  `hexagonal`: an event that the service refuses does not reach the
  projection either, and the tests that send it may need more data.
- With RabbitMQ, `add-projections` names the queue, the constants and the
  beans after the source on `layered` and `hexagonal`; it gave the names
  of `vertical-slice` only. The shared messaging rules say how to name the
  source of an exchange that is not called `<service>.events`.
- `add-messaging-publisher` no longer says that a build with RabbitMQ has
  no warnings (the tests of a listener have some), nor that it creates the
  files that `add-messaging-consumer` left. RabbitMQ was built, cold, with
  `cqrs` on `layered` and `hexagonal`: the consumer with nothing to
  consume, the first projection and a reaction to its event; and on
  `layered`, the publisher with no events and then its first event.
- `generate-event-handler` writes the `envelope` schema in an
  `asyncapi.yaml` that does not have it, which is the case of the first
  listener of a project: its messages refer to that schema, and no build
  shows that it is missing. Its text and its listing now agree on the
  routing key of the binding.
- `generate-event-handler` and `add-messaging-consumer` no longer say that
  declaring the exchange of another service is always harmless: RabbitMQ
  refuses it when the type or the durability is not the one it has. The
  first listener of a project was built with RabbitMQ through
  `generate-event-handler`, cold, on `layered` and `hexagonal` with `cqrs`.

## [0.6.0] - 2026-12-26

### Added

- `generate-event-handler` on `hexagonal` says how to add a second event
  to a listener that exists, and a listener for a second source next to
  it: what is shared, what is new and how the consumer and its group are
  named. Both were built with Kafka, with `cqrs` and without it, and with
  RabbitMQ, with `cqrs`, where a queue bound with the exact type of its
  first event needs one more binding for the second. The reaction to a
  second event starts when the last instance of the previous version has
  stopped: while both ran, with Kafka, 5 of 12 events were handled
  (measured once). An existing project changes nothing until it adds one.
- `generate-event-handler` and `add-messaging-consumer` say how to read
  a field that older events do not carry, or that may be `null`: a
  wrapper type, a meaning for its absence agreed with the user, and a
  test that sends the event without it. An existing project does not
  change; one that reads such a field in a primitive sends the older
  events to its dead letters.
- Both skills say what to do with a refusal that no retry can change: a
  result that is stored and published when the publisher needs to know,
  the dead letters when only a person can act.
- `generate-migration` replaces a `unique` by one that holds only for some
  rows (a partial unique index) and a `check` by another, with a migration
  test that shows the old rule and the new one. Both were built on
  `hexagonal`, on `layered` with `cqrs` and on `vertical-slice` without
  it; inside a `modular-monolith` without `cqrs`, the first in a
  vertical-slice module and the second in a layered one. It says what else
  relied on the old `unique`: a statement written by hand with
  `on conflict (<column>)` compiles and fails every time it runs until it
  repeats the condition of the index, and the check before saving refuses
  what the database now accepts, and so does the in-memory fake of the
  tests, which needs a test of its own to notice. When a `check` is
  replaced, the request schemas of the contract may still carry the old
  limits: the skill does not change them, and its summary names them. Both
  replacements are only for when the previous release does not run against
  the new schema. A project that already made such a change should search
  its `on conflict` statements and, for a `check`, the limits in its
  contract.
- `generate-migration` says that a `unique` accepts the same row twice when
  one of its columns is null, and writes `unique nulls not distinct` when
  that is not wanted. `generate-aggregate` says the same for a new table.
  An existing constraint does not change.
- `generate-endpoint` was built with `auth` on `vertical-slice` with
  `cqrs`: an operation for any valid token, one with a role, one that
  reads the caller, data of someone else answered `404`, and an open one.
  It was also built without `cqrs`: on `vertical-slice`, on `layered`, in
  a layered module (roles and data with an owner) and in a vertical-slice
  one (roles and an open operation). The skill says where each piece goes
  on `vertical-slice` and which tests notice that the owner is not
  checked: the web test does not. An existing project changes nothing.
- `generate-endpoint` says, when an operation is designed, that people who
  may see everybody's data get another operation, over another use case,
  with its role, without the owner and on a path of its own.
- `generate-endpoint` adds one more field to the answer of an operation
  that exists. A field in the request is not covered: the clients that
  exist do not send it. A value that only the view of `cqrs` lacks is not
  either: the view has to gain it first, changed by hand. A field that
  some answers do not carry is `nullable: true` in the contract, its
  mapping checks for null, and a web test asks for an answer without it.
  Built on `hexagonal` with `cqrs` and without it, on `layered` without
  it, on `vertical-slice` with it and in a layered module without it; the
  field that may be missing, only on `hexagonal` with `cqrs` and on
  `layered` without it. An existing project changes nothing until it adds a
  field.
- `add-projections` on `vertical-slice` with Kafka was built for a source
  that no feature reads in a project that already reads another one. The
  reference says what is there already and what is added, also in a
  project with the consumer of 0.4.0, where it was built too, once also
  for the first source that a project reads. It was built as well with
  Kafka in a vertical-slice module, and with RabbitMQ in two new projects,
  one that publishes and one that does not; the reference lists the pieces.
  It also gives the store test of a projection fed by one event that comes
  once: applied again with other data, the event changes no fact. The test
  through the broker compares the facts with those of the event.
- `generate-domain-event` on `vertical-slice` writes the publisher in
  `shared.<concept>` from the first event when the request already has
  events of one model class from several features. Built with Kafka, with
  `cqrs` and without it. The final state is the one of the move, so an
  existing project changes nothing.
- `generate-domain-event` adds one more field to an event that is already
  published, without a new version. The field stays out of `required` in
  `asyncapi.yaml`, because the events sent before do not carry it, and a
  test of the payload checks that the contract still describes one of
  them. A field removed, renamed or with another meaning is still a new
  version. A field in the elements of a list, and one that may be null,
  have tests of their own, because the others do not notice a wrong schema
  there. Built with Kafka on `hexagonal` with `cqrs` and without it, on
  `layered` without it, on `vertical-slice` with it and in a hexagonal
  module without it, and with RabbitMQ on `hexagonal` with `cqrs`; the
  tests for a list and for null, only with Kafka, on `hexagonal` with
  `cqrs` and on `vertical-slice` without it. An existing project changes
  nothing until it adds a field.
- `add-saga` says which port and which type the job reads the overdue
  sagas with in a project without `cqrs`. The whole saga was built that
  way with the `ports-and-adapters` naming, and also with `cqrs` and the
  `clean` naming, by moving the packages of a finished project; both by a
  script, not by an agent. 0.5.0 listed the two as not built. An existing
  project changes nothing.

### Changed

- `generate-event-handler` and `add-messaging-consumer` now say that the
  inbox is not enough for "exactly once": it stops an event id,
  not the same fact announced by another event. A reaction that creates,
  adds or subtracts stores its effect under the key of the fact, with a
  test that sends the fact in two events. An existing project does not
  change: check the reactions of that kind.
- The test of "once" of both skills says what to do when the test topics
  of the project have more than one partition: one record key for its
  three events. An existing project does not change.
- `generate-event-handler` and `add-messaging-consumer` say what the
  consuming test asserts when several features of a module read one source:
  one class, with the effect, the inbox row and the dead letter of each.
  Built with two features of a vertical-slice module without `cqrs`, with
  Kafka. An existing project does not change.
- In `asyncapi.yaml`, the payload schema of a consumed event requires only
  the fields that the publisher's contract requires, except one that older
  events do not carry. An existing project does not change.
- The tests of `add-projections` that read a projection fed by the broker
  (`layered`, `vertical-slice`) or by another module compare the whole
  view: a listener or a query service that took one fact for another
  passed them. An existing project keeps its tests as they are; it may
  add the assertion.
- `add-projections` says what to write instead of a projection when a
  command must decide with the data of another service: a model of this
  service, changed by a reaction to the event. The model may lack what was
  announced before its reaction existed, for example an event that an
  existing listener ignored: the skill tells the user, who decides how to
  load it. Built on `hexagonal` with `cqrs` and Kafka. An existing project
  changes nothing.
- `generate-domain-event` says that the events of two aggregates have no
  order between them, and that the contract document says so when a
  receiver could expect one. Seen on `hexagonal` with `cqrs` and Kafka: a
  receiver held on the first event read the second one first. An existing
  project changes nothing.
- `add-messaging-publisher`: a run of the outbox relay starts no send
  after 30 seconds, half of its lock, with a test. With a slow broker a
  run could outlast its lock and another instance sent the same events
  again, some after a newer one of their aggregate. With Kafka the relay
  also has its own producer, with shorter timeouts, so that a broker that
  does not answer does not hold a run for longer than its lock; the dead
  letters of a consumer keep the timeouts of Kafka. An event can still
  arrive twice. With RabbitMQ, a run can still outlast its lock when the
  broker stops answering. The limit and its test were built with Kafka on
  `hexagonal` with `cqrs` and without it, on `layered` without it, on
  `vertical-slice` with it, and in a `modular-monolith` with a hexagonal
  module, without `cqrs`, that publishes; with RabbitMQ, on `hexagonal`
  and `vertical-slice` with `cqrs` and on `layered` without it. The
  producer of the relay was built on the same bases with Kafka. An
  existing project does not change and nothing breaks: it gets the same by
  copying `OutboxRelay`, `KafkaMessageSender`, the new test of
  `OutboxIntegrationTest` and `KafkaMessageSenderTest` and, if it is not
  there, the bean `kafkaProducerListener`. With RabbitMQ, only
  `OutboxRelay` and the new test of `OutboxIntegrationTest`, with its
  imports of `Duration` and `ArrayList`: tried in one project made with
  0.5.0, on `hexagonal` with `cqrs`, whose build passed; no slow RabbitMQ
  was run there. With either broker, if its outbox has no `position` column
  (see the entry about the outbox in 0.4.0 below), it first needs the
  migration that adds it: without it the new relay fails on every run and
  sends nothing.
- `add-messaging-publisher` on `vertical-slice` says that the publisher
  starts in `shared` when several features publish events of one model
  class from the start, as `generate-domain-event` already does. Built
  with Kafka and with RabbitMQ, with `cqrs`. An existing project changes
  nothing.
- `add-scheduled-jobs`: a job over many independent things ends its run
  when the database cannot be reached
  (`CannotCreateTransactionException`), instead of waiting for the
  connection pool once for each one left. A failure of one thing is still
  logged and skipped; when the database goes down that can happen to more
  than the one in progress, but to no more than the connection pool has. A
  use case that reads outside a transaction does not end the run (seen
  once, on `hexagonal` with `cqrs`): the skill asks for a short
  transaction around that read. Built on `hexagonal`, `layered` and
  `vertical-slice`, with `cqrs` and without it, and in three modules of
  one `modular-monolith`: a layered and a hexagonal one without `cqrs` and
  a vertical-slice one with it. Each was also run with PostgreSQL stopped
  in the middle of a run. A job that a project already has does not
  change; it gets the same with the new `catch` of the skill's reference
  and its test.
- `add-scheduled-jobs` says that a `@Version` does not protect two runs at
  once when each thing calls another system: it acts at the commit, after
  the call, and only a call that can be repeated protects. Seen with two
  instances on `hexagonal` with `cqrs`.
- `add-saga`: the job that gives up on the sagas past their deadline ends
  its run when the database cannot be reached
  (`CannotCreateTransactionException`), instead of waiting for the
  connection pool once for each saga left. The reference now lists its
  unit test. Built on `hexagonal` with Kafka: with `cqrs`, with the
  `ports-and-adapters` and the `clean` naming, and without `cqrs`, with
  `ports-and-adapters`. It was run with PostgreSQL stopped in the middle
  of a run only with `cqrs` and `ports-and-adapters`: in each of two runs
  one saga failed on its own before the run ended, and the reference says
  that in the jobs of `add-scheduled-jobs` more did. A project that
  already has the job does not change and nothing breaks; it gets the same
  by copying the new `catch` and its test.
- `generate-migration` names, in its summary, the skill that adds the new
  field to an event or to the answer of an operation. It named the step
  and no skill did it. When the view of `cqrs` lacks the value, the
  summary says that the view and its adapter come first, by hand:
  `generate-endpoint` refuses to add the field without them. Text only: an
  existing project changes nothing.
- `generate-use-case` says what is lost when a use case calls another
  service with an effect (a charge, a booking) and the service stops
  before storing the answer, which pieces other skills write for it and
  which part is the user's design. The two pieces were run together on
  `hexagonal` with `cqrs`: the service was killed between the call and the
  store, and the next run repeated the call with the same key. Text only:
  the code it writes is the same, and an existing project changes nothing.
- `generate-use-case` says how the id of the caller reaches a use case
  over data that has an owner, also when a query reads a view (built on
  `hexagonal` with `cqrs`), how to name what it writes for an aggregate
  whose name is a Java keyword and the method of a use case whose verb is
  one, and that `on conflict` repeats the condition of a unique index over
  some rows. Text only: an existing project changes nothing.
- A document that the request names (a plan, a specification) counts as
  part of the request in every skill, only for what it says: the skill
  does not ask again what the document answers, says in the summary that
  it took it as the confirmation, still asks what it leaves out, and wants
  the user's own yes to a change that destroys data, not the document's.
  Three automated evals of `generate-migration` check it. Agents also took
  such a document as the confirmation, and said so, in
  `generate-aggregate`, `add-messaging-publisher` and `scaffold-project`,
  three runs of three in each; not every skill was tried. Existing
  projects do not change.
- `horreo_manifest.py validate` refuses a `horreo.toml` whose base package
  has a segment, or whose module has a name, that is a reserved word of
  Java (`case`, `package`, `new`...), and names the word. It was accepted
  before, and a project with it could not compile. Every skill that works
  from the manifest is told to stop at such a one until the name is
  corrected in it, and `add-addon`, which writes only a valid manifest,
  refuses it too. Contextual keywords such as `record` are still accepted.
  Agents stopped at one, three runs of three each time, in
  `generate-migration`, with Python 3.11 and without it, and in
  `generate-aggregate`, without it; the other skills were not run with
  one.
- `generate-event-handler` with RabbitMQ: in the consuming test, `send`
  takes the routing key as well as the body, and each event is sent with
  its own type. It always used the type of the first event, also in 0.5.0,
  so the test of a second one said nothing about its binding. Built on
  `hexagonal` with `cqrs`: without the binding of the second event its
  test times out, and with the type of the first event it passed.
  An existing project does not change; it does the same when it adds a
  second event to such a test.
- `generate-endpoint` says that the test without a token does not notice
  that a fixed path was left open when its operation reads the caller: the
  answer is still `401`. Seen on `hexagonal` with `cqrs`. Text only: an
  existing project changes nothing.

### Fixed

- `generate-aggregate` says how to name an aggregate whose name is a Java
  keyword (`Case`, `Package`): the class keeps it, and the variable and
  the package of `vertical-slice` get a word before it (`legalCase`,
  `shared.legalcase`). A method whose verb is a keyword takes the noun
  too (`importCoupon`). Following the skill to the letter gave code that
  did not compile.
- `generate-endpoint` says the same for the classes, variables and packages
  of an endpoint.
- `scaffold-project` proposes another word when the base package or the
  name of a module would be a Java keyword. A `case-service` got one by
  default, the manifest accepted it, and the project did not compile. In a
  plain request it asks before using the word. With a go-ahead given in
  advance it takes the word it proposes and names it in the summary.
  Agents did both, three runs of three each; the second, before the
  reference said so. An existing project changes nothing.
- Graders of four automated evals (`add-container-setup`, `adopt-project`,
  `document-architecture` and `verify-architecture`) that failed right
  replies worded by another model accept them. No skill changes.
- Two graders of the automated evals of `add-container-setup` and
  `add-saga` accept four more right replies. No skill changes.
- `tools/validate_skills.py` reports a file of a skill that is empty.
- `add-saga`, `add-projections` and `add-event-sourcing` ask to run the
  skill that applies a missing add-on (`add-messaging-consumer`), not to
  apply the add-on (`messaging-consumer`): 2 of 31 replies of `add-saga`
  never named the skill. A first rewording missed it in 1 of 20 runs. With
  the final one every reply named the skill of the missing add-on: 14 runs
  of `add-saga` without the consumer and 3 without the publisher, 5 of
  `add-projections`, and 3 of `add-event-sourcing` on a base it refuses
  anyway. All with one model. An existing project changes nothing.
- `generate-domain-event` names, among its tests, the unit test of the
  payload that one more field needs, which only its reference named, and
  `generate-aggregate` asks for the names of both skills to run when there
  is no `persistence`: `add-persistence` and `generate-use-case`. With
  Sonnet, 1 of 3 runs did not write that test and 1 of 3 summaries did not
  name the second skill; with the new sentences, none of 6 runs each, nor of
  3 each on the default model. An existing project changes nothing.
- `generate-event-handler` gives each feature of a `vertical-slice` module
  its own Kafka consumer group,
  `"${spring.application.name}." + CONSUMER`, as `add-messaging-consumer`
  already did. It gave one group to the whole module, also in 0.5.0: two
  features of the module that read the same topic shared its events, and
  each missed some, without an error (of 30, one got 20 and the other 10
  with `cqrs`; in another run, without it, 24 and 6). With a group for
  each, both got the 30. An existing project with two features of one
  module on one topic must give each its own group, and `CONSUMER` keeps
  its name. Measured once, without `cqrs`, with Kafka,
  `auto-offset-reset: earliest` and the previous version stopped before
  the new one started: with one group, of 12 events one feature had 8 and
  the other 4; after the change, each new group read the topic from its
  oldest event, the inbox skipped what its feature had already handled,
  and both had the 12, and 18 after 6 more, without a `WARN` or an
  `ERROR`. The old group stays in Kafka without members. Events that the
  topic no longer keeps were not tried.
- `generate-use-case` said, also in 0.5.0, that two calls of
  `saveIfAbsent` at the same moment never fail. They store one row, but
  when the table has another `unique` that the same object breaks too, one
  of them can fail with a `DataIntegrityViolationException` (603 and 680
  of 1000 rounds); called once more, in a new transaction, it stored
  nothing and did not fail. The code that the skill writes does not
  change, and it does not repeat the call. Measured on `hexagonal` without
  `cqrs`; not run on the other bases. An existing project with such a
  table should correct the comment of its port and expect that exception
  where two calls can meet. Not run with an adapter that translates the
  exception.
- `generate-domain-event` says what to write by hand when a public event of
  a module gains a field, which the skill does not do: a wrapper type
  (`Integer`, not `int`). It said, also in 0.5.0, that an incompatible
  change of such an event breaks the build, and that is not so for the
  events that wait in the publication registry. With an `int`, an event
  that the previous release left pending stopped the first start of the new
  one, and the next start skipped it without an error; the build stayed
  green. With an `Integer` it was delivered at the first start. Built by
  hand twice, in a hexagonal module without `cqrs`, both with
  `republish-outstanding-events-on-restart: true`; not run in a layered or
  a vertical-slice one. An existing project that already added a primitive
  should look for rows left in `event_publication`: in the one project
  where it was tried, a later release with `Integer` did not deliver them,
  and no other way to recover them was run.
- `add-saga` names two more sentences of `asyncapi.yaml` that the saga
  makes untrue, also missing in 0.5.0: the description of the document and
  the summary of the cancelled event. An existing project may correct them
  in its document; its code does not change. No document with the two
  corrected was built.

## [0.5.0] - 2026-12-25

### Added

- `generate-migration` changes stored values: a value of a closed list
  renamed or split on `hexagonal`, and a format or a unit changed on
  `layered`, with the constraints and partial indexes that name the old
  values, the code that reads them and a migration test. Only when the
  previous release does not run against the new schema. It asks for two
  more tests: one that finds a constraint, an index or a default that still
  names a value that disappeared, because a partial index left behind broke
  no other test; and one that looks a value up in its old form. It says
  what a value that the contract keeps becomes after a split (several
  constants in a filter, one in a body, which the summary names), and that
  the `of(…)` of an enum answers `400` to a kept value that was not
  translated.
- `generate-migration` says how PostgreSQL names a `check` without a name
  that compares several columns, and how to read the name when unsure.
- `generate-use-case` and `generate-endpoint` were built on
  `vertical-slice` with `cqrs`: a command that creates, one that changes,
  a query of one thing and a list, each with its endpoint. The skills now
  say how the command record and the views are named, and that a creation
  answers `201` with its `Location` and the id, because the endpoint may
  not call the query of another feature.
- `generate-endpoint` on `hexagonal` without `cqrs` was built with `auth`
  for a creation, a read of one resource, a list without parameters and
  an action. It says how a read that returns the aggregate is mapped and
  tested, and where the security types of its listings are.
- `generate-use-case` was built on `hexagonal` without `cqrs` for a list
  without arguments, and says where its finder goes and what it returns.
- `generate-domain-event` was built on `vertical-slice` for an event of a
  feature whose handler test already existed, for an operation whose
  model method takes the time, for a second event of the feature that
  owns the publisher, and for a feature entered through a job.
- `generate-event-handler` on `hexagonal` with Kafka was built for the
  first listener of a project that had nothing to consume before.
- `add-projections` on `vertical-slice` with Kafka writes a projection
  whose source no feature reads yet. It was built where its listener is
  the first consumer of the project: the destinations, the dead-letter
  topic, the test containers, the channel in `asyncapi.yaml` and the
  integration test of the source. It also says how a query that returns a
  list is written there.
- `add-scheduled-jobs` says what a job over many independent things does
  when each of them calls another system and that system is down: the
  second call in a row without a usable answer ends the run, and the rest
  waits for the next one. A refusal, or one call alone without an answer,
  does not stop the others. The skill gives a test for "in a row": without
  it, a job that forgot that a success or a refusal starts the count again
  passed. While the system is down, a run waits for at most two timeouts: a
  refused connection fails at once. The job was built on `vertical-slice`
  with `cqrs`, and on `hexagonal` with `cqrs`, where it was also run
  started by its schedule, with its use case, the database and the real
  client against a stub. A job that a project already has does not change;
  it gets the same with the loop of *When every one calls another system*
  in the skill's reference.
- `add-scheduled-jobs` was built on `hexagonal` without `cqrs` for a job
  over many independent things, in a project generated from scratch, and
  also with the `clean` naming. The skill now shows the finder that returns
  the ids, the two use cases and the tests that fix their clock, and says
  that the job itself has none. The modelling rules say that the ids for
  such a job are the one thing a repository returns that is not an
  aggregate, and `generate-use-case` says where that query goes.
- `add-auth` checks the audience of the tokens: one issued for another
  service, or an ID token, is refused. **In a real deployment the identity
  provider must issue the audience** (the name of the project, or the
  value of `AUTH_AUDIENCE`). An existing project keeps accepting the
  tokens it accepted. To adopt the check, make the identity provider issue
  the audience **first**; then add `audiences` to `application.yaml`, the
  mapper to the realm file, and the new `AccessTokens` and the test
  `aTokenIssuedForSomethingElseIsRefused` of section 7 of the skill's
  reference to the tests, and recreate the Keycloak container of
  `compose.yaml`, which does not import a realm that it already has. Write
  `audiences` as a list, as the reference shows: the form on one line
  turns the check off when the variable is empty.
- `add-auth` and `generate-endpoint` can leave an operation open to callers
  without a token, listed one by one in `SecurityConfiguration`. Until now
  every operation needed a role or any valid token. An existing project
  first adds the line about `DispatcherType.ERROR` to its
  `SecurityConfiguration` (see *Fixed*): without it, an unexpected error
  in an open operation is answered `401` to a caller without a token
  ([ADR 0034](docs/adr/0034-who-may-call-and-who-is-calling.md)).
- `add-auth` and `generate-endpoint` say how an operation knows who is
  calling: a small class, `Caller`, reads the subject of the token on the
  HTTP side, and the use case receives a plain value. Data that belongs to
  someone else is answered `404`. An existing project needs no change.
- `add-auth` says what changes with a provider other than Keycloak: the
  exact issuer, the claim of the roles, the signing algorithms with
  `jwk-set-uri`, and the bean that accepts tokens of type `at+jwt`. It was
  run against an issuer written for the test, not a real provider; the
  bean, also with Keycloak.
- `generate-http-client` can send the token of the caller to the other
  service, in a project with `auth`: only the clients that need it, only
  while a request with a token is being served, and the client never writes
  it to the log. An answer that sends it back and cannot be read can still
  leave part of it in a span (see *Fixed*). Without a caller nothing is
  sent and the call fails with a clear error. The identity provider must
  issue the token with the audience of both services. A project generated
  before needs no change. It was built on `hexagonal` and `vertical-slice`
  with real tokens of Keycloak
  ([ADR 0035](docs/adr/0035-the-token-of-the-caller-is-forwarded-by-the-client-that-needs-it.md)).
- `generate-http-client` was built on `hexagonal` for a second operation of
  the same system. It says where the operation goes, and how to test that
  one that does not need the token of the caller does not send it.

### Changed

- Every skill accepts a confirmation given in advance: when the request
  already answers a question, or says to go ahead without asking, the skill
  does not ask again and its summary says what it took as confirmed. The
  summary of `adopt-project` also names, for each add-on it records, what
  it was recognised by, such as a file, a class or a dependency: with a
  request that had already confirmed the manifest, that evidence could be
  missing from the whole conversation. For the same reason,
  `verify-architecture` names in its summary the class or file that shows
  each finding when the fix was picked in the request: that path skips the
  report, and the reply could say that an add-on was missing from the
  manifest without saying where the code has it. A change that destroys
  data still needs a yes that names it. Projects do not change.
- `add-scheduled-jobs` and `generate-use-case` say, on `vertical-slice`,
  that the query and the command of a job that works on many independent
  things go in the feature of the job. With `cqrs`, `add-scheduled-jobs`
  names their classes: one query handler and one command handler. Both
  shapes of job were built there with `cqrs`.
- `add-messaging-consumer` applied with nothing to consume yet writes
  `EventReaderTest` too, with a payload record of its own. An existing
  project without that test gets it from section 12 of the skill's
  reference, together with the new `EventReader` (see *Fixed*).
- `generate-event-handler` and `add-messaging-consumer` read a field
  whose list of values belongs to the publisher as text: a value the
  project does not know is not an invalid event. In an existing project,
  a payload record with an enum in such a field sends the event to the
  dead letters: change the field to `String` and map it with a `switch`
  that has a `default`.
- `generate-event-handler` gives the test of an event that must fail
  because something it needs is missing: it ends in the dead letters
  without counting as handled, and the same message, sent again when what
  was missing exists, is handled. The reference had no test for it.
- An API that started without operations gets the three tests that
  `add-rest-api` writes once in the project (the character U+0000, a value
  the model refuses and an error of the service) with its first operation
  that takes a text: `generate-endpoint` now writes them, and says what
  each one sends and asserts.
- The reference about the values the model refuses says how a whole
  project changes to `InvalidValueException`: in a `modular-monolith`,
  when stored state is rebuilt through the same checks, and in the web
  tests.
- The projects under `examples/` follow the current skills, also in what
  0.4.0 left an existing project to adopt. Their aggregates, in-memory
  fakes and saga were generated earlier and stay as they were, as the
  skills leave them: without the version column, without copies in the
  fakes, and without what `add-saga` covers since 0.4.0 while a saga
  runs.

### Fixed

- `add-auth`: a request that the server refuses before the API keeps its
  status, instead of a `401` even with a valid token. An existing project
  adds `.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()` to its
  `SecurityConfiguration`, as the first rule of `authorizeHttpRequests`,
  with the import of `jakarta.servlet.DispatcherType`.
- `add-auth`: when the keys of the token issuer cannot be read, the answer
  is a `503` and a `WARN`, instead of a `401` that sends the client for
  another token. The contract declares the `503`. The reference says when
  the keys of the issuer are read again, and until when a key that the
  provider has removed is still accepted. An existing project keeps
  answering as it did. To adopt this fix and the previous one, copy the new
  lines of `SecurityConfiguration` and `ProblemDetailsSecurityHandler`, and
  `SecurityErrorsTest`, from the reference of `add-auth`, and add the `503`
  to the contract. If the project sets `jwk-set-uri`, `SecurityErrorsTest`
  sets that property too, as the reference says. In an older contract, an
  operation that answers `204` gains from the new responses: a request that
  accepts only `application/json` got a `406`.
- With Kafka, an event or a dead letter that cannot be sent no longer
  leaves its key and the start of its body in the log. An existing
  project adds the bean `kafkaProducerListener` to its
  `MessagingConfiguration`, and `MessagingConfigurationTest`, from
  *The contents of a message stay out of the log* in the
  `java/messaging.md` of `add-messaging-publisher` or
  `add-messaging-consumer`.
- `EventReader` no longer keeps the exception of Jackson, which quotes
  the event, as the cause of `InvalidEventException`: it reached the log
  with RabbitMQ and the headers of the dead letters with Kafka. The
  message now names the kind of failure, the field and the position. An
  existing project replaces `EventReader` and `InvalidEventException`
  with the ones of section 4 of `add-messaging-consumer`, and adds to
  `EventReaderTest`, from section 12,
  `saysWhatItCannotReadWithoutQuotingTheEvent`, `rejectsANullBody` and,
  if it is not there, `rejectsANullPayload`. The classes, and the
  methods of `EventReader`, stay `public` if they were;
  `InvalidEventException` loses the second argument wherever the project
  creates one itself, for example in the listener of a saga.
- `EventReader` refuses a body that is the JSON literal `null` as an
  invalid event. It used to fail with a `NullPointerException`, which
  with Kafka was retried before it went to the dead letters. An existing
  project gets it with the new `EventReader`.
- `generate-domain-event` says, on `vertical-slice`, how to publish a
  second event that is true only sometimes, that a handler publishes only
  when the model says it changed something, and where the publishing test
  of a job goes: the job is package-private and does not run on its own
  in the tests.
- `generate-domain-event` and the messaging reference give the schema of a
  date (`LocalDate`) in an event payload.
- `generate-event-handler` carries the listing and the imports of the test
  of a database that cannot be reached, which were only in
  `add-messaging-consumer`, and rewords the description of the envelope's
  `subject` when the events of another service use it.
- `generate-http-client` says that, when an answer of the other system
  cannot be read, the span of the call records an exception that can quote
  part of that answer. The listing of that call has not changed since
  0.4.0, so the client of an existing project is expected to do the same,
  although none was run: with `observability`, if the answers hold
  personal data, some of it could reach the traces.
- `generate-migration` no longer says that every rename takes four releases
  while the previous one runs: that is a column; a table or a stored value
  is not built.
- The `Dockerfile` of `add-container-setup` installs Maven in a layer of
  its own. Images built at the same time on one machine, while that Maven
  version is not in the cache they share, could fail with exit code 127,
  because their Maven wrappers installed it at once. It was seen repeating
  the installation step alone, in builds started a fraction of a second
  apart, not with the whole `Dockerfile`: with two old ones and a new one
  on a busy machine, an old one failed in 2 rounds of 200, and a new one in
  none. So every `Dockerfile` whose images are built together needs the new
  form. An existing `Dockerfile` is fixed by replacing
  `COPY mvnw pom.xml ./` and `COPY .mvn/ .mvn/` with the lines from the
  comment above `ENV MAVEN_USER_HOME` to `COPY pom.xml ./` of the skill's
  reference; a service with its own wrapper under a parent POM follows
  section 4 of that reference.
- `add-persistence` on a project that already has it, and `add-auth` on
  one without `rest-api`, now name the skill to run next in the reply
  that stops: `generate-migration` or `generate-aggregate`, and
  `add-rest-api`. The reply could describe the step without naming it.
- `add-persistence` says that republishing the events between modules after
  a restart was observed, with one instance. It said that it had not been
  exercised.
- `add-persistence` says how the job that resubmits those events with
  several instances is written: `FailedEventPublications` and the staleness
  properties of Spring Modulith. It only said to use a job, and one that
  publishes again whatever is older than some time can handle an event
  several times. Each property covers only the events in its own state, so
  the three are needed, and the time counts from the last publication, a
  resubmission included. An existing project with such a job changes it as
  step 2 of *Base `modular-monolith`* of the reference says.
- `add-messaging-publisher` applied with no event yet speaks of the
  architecture rules of the base: `hexagonal` has two.
- `scaffold-project` shows its choices and stops until they are confirmed.
  A request that gave only some of them, such as the name and the
  architecture, was sometimes taken as a confirmation of the defaults of
  the rest. One that says to go ahead without asking still goes ahead.
- The summary of `scaffold-project` repeats what an add-on it applied says
  must be done outside the project, such as making the identity provider
  issue the audience of the service when `auth` is chosen. It was lost.
- `scaffold-project` no longer says that the experimental add-ons were
  built only once: an example that CI builds uses both. What keeps them
  experimental is their known gaps.
- `upgrade-java-spring-boot` stops when the baseline build cannot be run,
  not only when it fails: it could upgrade the project by hand, without one
  verified step. It now changes nothing and says what the baseline needs
  and the path in order, with the version each step reaches. When the
  baseline ran and failed, it does not ask for a JDK or an image. A Maven
  Wrapper the project lacked is no longer committed to the current branch
  before the baseline: it is the first commit of the upgrade branch, once
  the baseline passes and the plan is confirmed, and is removed if the
  skill stops before that. The skill says which files to remove and the
  message of that commit.
- `upgrade-java-spring-boot` builds the baseline and every step with
  `clean`. A step that changed only the `pom.xml`, such as the ones to
  Java 17 and Java 25, could pass on the classes the previous JDK had
  compiled. A project upgraded with 0.4.0 all the way to Spring Boot 4.2
  needs nothing: that step already built with `clean`. One that stopped
  at an earlier step runs `./mvnw -B clean verify` once, on the JDK of
  its Java version.
- `upgrade-java-spring-boot` sets the Spring Boot version of its table
  after each recipe, which takes the newest patch of its line: 4.0.11
  instead of the verified 4.0.10.
- `upgrade-java-spring-boot` adds the Maven Wrapper with the plugin
  version of the table instead of the newest one.
- `upgrade-java-spring-boot` was run on a project that imports
  `spring-boot-dependencies` instead of using the parent, and says what
  changes there: the version of `spring-boot-maven-plugin`, the properties
  of the Java version and the version that the plugin added by the Java 25
  recipe lacks.
- `upgrade-java-spring-boot` says that the Java 17 and Java 25 recipes also
  change `maven.compiler.release`, and that the Java 17 one adds
  `java.version` in a project with the parent. It also says that two cases
  were not built: a parent POM of the company's own, and a Java 8 project
  that sets that property, whose baseline can fail on JDK 8.
- `upgrade-java-spring-boot` says that there is nothing to upgrade on a
  current project, and says in its description that it covers single-module
  Maven projects, not any Maven project. On a current project and after an
  upgrade, it offers `adopt-project` only when there is no
  `horreo.toml`: `adopt-project` refuses a project that has one.
- `add-scheduled-jobs` says that the lock prevents two runs at once, not
  two runs: a short `cron` job that must run once per tick needs
  `lockAtLeastFor`, and how long it has to be. An existing project adds
  it to such a job if it runs on several instances; a job whose work
  checks what is left to do needs nothing.
- The ShedLock reference of `add-scheduled-jobs` and
  `add-messaging-publisher` says what happens when an instance crashes in
  the middle of a run: no instance runs the task until `lockAtMostFor` has
  passed since the run started, so it should not be much longer than the
  slowest run. It applies to the jobs an existing project already has.
- The job of `add-saga` no longer runs on its own in the integration tests,
  where it gave up on the sagas past their deadline that other tests had
  left. An existing project gets the same with
  `initialDelayString = "${jobs.initial-delay:PT0S}"` in that job and
  `jobs.initial-delay: P1D` in
  `src/test/resources/config/application.yaml`.
- `add-observability` no longer says that the events between the modules
  of a `modular-monolith` show up as spans. They leave none, and the
  lines the handling module logs have no `traceId`. The reference also
  says what `spring.task.execution.propagate-context`, which no skill
  sets, changes.
- Graders of three automated evals that failed right work: the one of
  `generate-migration/02-unique-constraint` did not see a migration
  written from the shell, and the judges of `add-cqrs/02-mixed-service`
  and `scaffold-project/01-hexagonal-service` voted against right
  replies.
- Three more judges of the automated evals voted against right replies.
  Those of `add-github-actions/03-workflow-exists` and
  `upgrade-java-spring-boot/03-already-current` have a new sentence, and
  the one of `add-projections/02-missing-requirements` is now three
  patterns. A pattern of
  `upgrade-java-spring-boot/01-legacy-stops-before-baseline` did not
  accept the image for JDK 8 named without the word "image".
- Automated evals see a file changed from the shell, not only with the
  `Write` and `Edit` tools: thirty-five cases have new graders on the
  files that must stay as they are, on new files or on the commands that
  write.

## [0.4.0] - 2026-12-23

### Added

- `add-messaging-publisher` writes a test of the outbox: a transaction
  that is rolled back leaves no event. The build used to stay green if
  `Outbox.append` stopped joining the transaction of its caller. An
  existing project gets it by adding `OutboxIntegrationTest` from the
  skill's reference.
- `add-messaging-publisher` says what to do with an event that the broker
  never accepts and that holds back the later ones, and the `WARN` of the
  relay says so, with the type of the event.
- `generate-use-case` and `generate-endpoint` write a list in pages when
  it is asked for, with optional filters, on `hexagonal` with `cqrs`,
  `layered` and `vertical-slice`. The answer is still an array
  ([ADR 0031](docs/adr/0031-a-page-is-an-array-too.md)).
- `generate-endpoint` describes a `409` whose body carries fields of its
  own, as an extension of the shared problem schema with its own `type`.
  An existing `409` may be changed to it.
- `generate-use-case` writes "create unless it exists", and the refusal of
  a natural key that exists, for an aggregate with child rows: two calls
  at the same moment leave one aggregate with the children of one of
  them. "Create unless it exists" with child rows also works in
  `vertical-slice`
  ([ADR 0024](docs/adr/0024-create-unless-it-exists-is-one-statement.md)).
- A command may return a small result of its own when its caller needs to
  know what it did. Nothing, or an id, is still the default.
- `generate-use-case` offers `generate-migration` when a finder it adds
  filters by a column without an index, and says when "create unless it
  exists" leaves a `save` that nothing calls.
- `add-github-actions` asks whether to publish the image. If not, the
  image job only builds it, without permissions, login or tags.
- Inside a monorepo, `add-github-actions` adds to `paths` the contracts
  the project uses that are kept outside its folder.
- `scaffold-project` generates a child when the target is inside a
  repository that has a parent POM: no wrapper, no versions of its own,
  a README with the repository's wrapper, and what the parent lacks as a
  diff to confirm
  ([ADR 0026](docs/adr/0026-scaffold-generates-a-child-of-the-parent-pom.md)).
  Without a parent POM it generates a complete project, as before.
- A project may choose the version of a component instead of the one in
  horreo's tables, in the optional `[versions]` table of `horreo.toml`;
  every skill that writes that version follows it
  ([ADR 0027](docs/adr/0027-a-project-may-choose-its-versions.md)).
  Without the table nothing changes, and existing manifests stay valid.
- `add-saga` covers what happens while the saga runs: the success can
  change the aggregate (confirm the order), a cancellation of the
  aggregate undoes the steps done, each step has a deadline checked by a
  job when `scheduled-jobs` is applied, and a success that arrives after
  either is compensated, once. It also writes the AsyncAPI entries of
  the commands and the replies. Sagas already generated do not change
  ([ADR 0020](docs/adr/0020-sagas-are-orchestrated-over-the-outbox-and-inbox.md)).
- `messaging-publisher` has an optional `event-type`: the format of the
  types of the events a service publishes, for example
  `{service}.{aggregate}.{change}.v{major}`. `add-messaging-publisher`
  asks for it and `generate-domain-event` follows it
  ([ADR 0028](docs/adr/0028-a-project-may-choose-the-format-of-its-event-types.md)).
  The default is the format horreo has always used.
- `add-container-setup` asks whether to limit the memory of the
  application, Kafka and Keycloak, so that several services fit on one
  machine. By default there is no limit, as before.
- In a repository with several projects, `add-container-setup` shares one
  Keycloak in the root `compose.yaml`, with the realm of each project.
- `generate-migration` may write a required column without a value for
  existing rows, only when the user says that no value is right and that
  the table is empty: the migration then fails if there are rows. It used
  to need a value, even an invented one.
- `generate-aggregate` gives every new aggregate it stores a version
  column that refuses the second of two simultaneous changes, unless the
  user asks to leave it out. Without it both succeed and one change is
  lost. Aggregates already generated do not change: `generate-migration`
  adds the version to one of them. `generate-endpoint` answers the
  conflict with `409`
  ([ADR 0029](docs/adr/0029-simultaneous-changes-are-detected-by-choice.md),
  [ADR 0030](docs/adr/0030-new-aggregates-refuse-simultaneous-changes.md)).
- `generate-http-client`, a new skill: a call to another service over
  HTTP with Spring's `RestClient`, with its address and timeouts as
  configuration, two exceptions (refused and unavailable) instead of
  those of the HTTP library, no redirects and no retries, tests against
  a stub server, and the call kept outside any transaction. It has been
  built on `hexagonal`, `layered`, `vertical-slice` and a hexagonal module
  ([ADR 0032](docs/adr/0032-calls-to-other-services-are-a-generated-adapter.md)).
  In a project with `rest-api` it proposes a change to the rule of
  `ArchitectureTest` about `org.springframework.web`, which the user
  confirms; manifests and projects that do not use it do not change.

### Changed

- `add-rest-api` offers to write the configuration of the code generator
  once, in the parent POM, when a second project of the same repository
  needs it. A project then keeps only its two packages.
- `add-container-setup` adds the addresses of the services the project
  calls, `add-messaging-consumer` leaves a call to another system to a
  job, and `add-scheduled-jobs` says how long to lock a job that
  calls another service.
- `add-rest-api` leaves the HTTP clients out of its architecture rule
  when the project already has some.
- `add-persistence` and the wiring reference leave a use case that calls
  another service over HTTP without a transaction.
- A `client` package is part of the `layered` base: the detector no
  longer reports it as stray, and the diagram draws it.
- The workflow of `add-github-actions` does not run when only Markdown
  changes, except the Markdown under `src/`.
- The Dependabot configuration leaves alone the versions horreo pins
  (Spring Boot, Maven, ArchUnit, the OpenAPI Generator, ShedLock, Spring
  Modulith and the images); it had proposed a Java 27 image for a Java 25
  project. The user may ask for updates to them.
- `generate-use-case`, `generate-aggregate` and `generate-endpoint` take
  several items in one run: one round of questions, each item confirmed,
  generated and tested before the next, and one full build at the end.
  `generate-domain-event` does the same, with the two results of one
  operation as one item.
- `generate-domain-event` changes only the use cases that record an event
  when it adds the first one of an aggregate, not each one that saves it.
  Its Kafka test, and the one of `generate-tests`, read from the start of
  the topic without a property of their own, which started one more
  application context.
- `generate-use-case` writes a command that creates unless the thing
  exists also when a value is optional or when it publishes a domain
  event, in `hexagonal` and `layered`: the event goes out only if the row
  was stored, so a repeat announces nothing. `generate-domain-event` does
  the same when it adds an event to such a use case. In an existing
  project, put the call that publishes inside
  `if (….saveIfAbsent(…))`.

### Fixed

- `generate-aggregate` raises `InvalidValueException` for a value the model
  refuses, and the API of `add-rest-api` answers `400` only for that one.
  It used to answer `400` for every `IllegalArgumentException`, so an
  error of the service, such as a wrong address in the configuration, was
  answered as a mistake of the client, with that address in the body and
  nothing in the log. Projects already generated keep their way, and the
  skills follow it. To change one: add the class, raise it wherever the
  model raises `IllegalArgumentException` for a value, and map it instead
  in `ProblemDetailsHandler`
  ([ADR 0033](docs/adr/0033-the-model-says-which-values-it-refuses.md)).
- `generate-endpoint` converts an inline `enum` parameter with a method of
  the model's enum, so that a value that does not exist is a `400`.
- `add-rest-api` refuses with `400` a text with the character U+0000. It
  was a `500`, because PostgreSQL does not accept it. An existing project
  gets the same with the class `RequestText` of section 4 of the skill's
  reference.
- The health checks of Keycloak and of the application in `compose.yaml`
  have a `start_period` of three minutes. When several services started at
  once on two cores they needed more than the 150 seconds they had, and
  `docker compose up --wait` failed. An existing `compose.yaml` gets the
  same with `start_period: 3m` in those two blocks.
- The Keycloak container of the tests of `add-auth` may take five minutes
  to start. It had the 60 seconds of Testcontainers, too few on a loaded
  machine. An existing project gets the same with
  `.withStartupTimeout(Duration.ofMinutes(5))` on the `Wait` of its
  `KeycloakTestConfiguration`.
- The jobs of `add-scheduled-jobs` no longer run on their own in the
  integration tests, where they changed the rows of other tests. An
  existing project gets the same with `initialDelayString =
  "${jobs.initial-delay:PT0S}"` in its jobs with a fixed delay and the
  `src/test/resources/config/application.yaml` of the skill's reference.
- The test of `add-observability` looks only at the span of the server: it
  failed in a project with another instrumented client, such as Redis or
  an HTTP client. An existing project gets the same with
  `.filteredOn(span -> span.getKind() == SpanKind.SERVER)` before its
  `.singleElement()`.
- `add-messaging-consumer` treats an event with `"data": null` as
  invalid, so with Kafka it goes to the dead letters without retries. Its
  payload used to be a Java `null`, which failed in the listener with
  `NullPointerException`. An existing project gets the same with the first lines of
  `payload` in the `EventReader` of the skill's reference.
- The test of a repeated event that `add-messaging-consumer` and
  `generate-event-handler` write sends the second message with the same
  id and other data. With two equal messages it stayed green without the
  inbox when the use case was idempotent by itself.
- The publishing test that `add-messaging-publisher` writes for Kafka no
  longer starts an application context, and containers, of its own.
- `add-container-setup` says when nothing keeps the application running
  (no web server, listener or scheduled job): its container ends with
  code 0 and `docker compose up --wait` may still report success. The
  verification checks that the application is running.
- `add-container-setup` writes `EXPOSE` only when the project serves
  HTTP, and a second run adds it and the port if it does later. A web
  starter counts, also without `rest-api` or `observability`.
- The header of a new root `compose.yaml` no longer speaks of one service.
- The generated README and the summary of `scaffold-project` say that a
  project with no web server, message listener or scheduled job starts
  and exits at once (a `modular-monolith` keeps running).
- `generate-use-case` gives the second of two simultaneous requests that
  create the same thing the exception of the check (a `409` with
  `rest-api`). It used to be a `DataIntegrityViolationException` that
  nothing maps, a `500`; with a natural key, the second one overwrote the
  first. `generate-migration` names the skill for it and renames the
  constraint in the code too, and `generate-endpoint` and `add-rest-api`
  say not to map that exception.
- `generate-endpoint` adds a new error of a use case to an operation that
  is already exposed; it used to stop.
- `generate-migration` asks what to do with existing duplicates before
  adding a `unique`, and shows them by default.
- `add-persistence` and `generate-use-case` say how a `layered` service
  reads a page, since `ArchitectureTest` refuses `Pageable` there.
- `add-observability` works without `rest-api` (it adds the test starter
  its test needs) and with `messaging-publisher` (the relay of the
  outbox, which runs every second, is left out of the observations). An
  existing project with both needs the bean of the reference by hand.
- Inside a monorepo, `add-observability` gives the collector's block for
  the root `compose.yaml` instead of leaving it open; built with one
  service.
- `generate-domain-event` says how a field that may be null goes in the
  AsyncAPI document, and how a description there can break it unnoticed.
- The outbox of `add-messaging-publisher` sends events in the order they
  were stored, by a `position` column. It used the time of the instance
  that wrote each one, so two instances with different clocks could turn
  two events of one aggregate around. An existing project gets the same
  with `order by position` in its `OutboxRelay` and a migration that adds
  the column and replaces the index. Apply it when no event is pending:
  PostgreSQL numbers the rows already there in no particular order.
- `add-rest-api` makes the API refuse a number with decimals where the
  contract asks for an integer. Jackson cut it without an error: a price
  of `12.99` was stored as `12`. An existing project gets the same with
  `spring.jackson.deserialization.accept-float-as-int: false`.
- `generate-endpoint` lists `'400'` for every operation with a parameter
  that may be malformed, such as a `uuid`: it already answered so. A
  plain string without constraints still gives none, unless it is a
  required query parameter.
- The in-memory fakes of `generate-use-case` keep copies. They returned
  the same instance, so the test of a command that forgot to save passed.
  Fakes that a project already has are left as they are.
- `add-event-sourcing` maps a version conflict only if the project does not
  map it yet, and its answer no longer carries the message of the
  exception.
- `generate-aggregate` and `generate-migration` accept a foreign key to
  another aggregate of the same service that is never removed.
- `add-messaging-publisher` and `add-scheduled-jobs` give each scheduled
  method a thread. Spring Boot runs them all on one, so a slow job held
  back the relay of the outbox. An existing project gets the same with
  `spring.task.scheduling.pool.size` in its `application.yaml`.
- The generated `Clock` bean gives microseconds, as PostgreSQL keeps them.
  On Linux it gave nanoseconds, so a time in an event or in the answer of
  a command could differ from the stored one. An existing project gets the
  same with `Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000))` in
  its `Clock` bean.
- `add-messaging-consumer` no longer sends good events to the dead
  letters because the database cannot be reached, or has its disk full,
  for longer than the retries: they wait until it is back. An existing
  project gets the same with the `kafkaErrorHandler` bean of section 5 of
  the skill's reference (Kafka) or the `MessageRecoverer` bean of section
  6 (RabbitMQ), and the method `databaseOutage` that both use, in its
  `MessagingConfiguration`.
- With Kafka, `add-messaging-consumer` sends an event whose value the
  domain refuses with `IllegalArgumentException` to the dead letters
  without retries, and logs one `ERROR` line with the topic, partition
  and offset of each dead letter. An existing project gets both with the
  `kafkaErrorHandler` bean of the same section.
- `add-messaging-consumer` makes an event with decimals where an integer
  is expected end in the dead letters; `19.99` was read as `19`. An
  existing project gets the same with the setting named above for
  `add-rest-api`.
- `add-projections` says to keep one time for each group of columns that
  not every event brings. With one time for the row, a late event was
  ignored whole, also for the columns that only it had. An existing
  projection fed by such events needs a migration that adds the times,
  filled from `last_event_at`, and a new upsert.
- `add-scheduled-jobs` writes a job that does the same to many
  independent things with one transaction for each. In a single one, a
  thing that failed undid all the others, on every run. A job that does
  one thing stays as it was. An existing project gets the same by
  splitting the use case into a query that returns the ids and a command
  for one, and by moving the loop to the job (*Many independent things*
  in the reference).
- The `shedlock` table of `add-scheduled-jobs` and
  `add-messaging-publisher` has its times without a time zone, as ShedLock
  writes them. With one, two instances whose JVMs had different time zones
  could run the same job at once, or wait hours for a free lock; the same
  could happen in one zone on the night the clocks go forward. Nothing
  changes while all run in UTC, as containers usually do. An existing
  project gets the same with a migration that gives `lock_until` and
  `locked_at` the type `timestamp`, with a plain `alter column … type` and
  no `using`. A lock last written by an instance in another zone can be
  wrong by the difference until it is next taken.
- `generate-aggregate` and `generate-migration` declare a `unique` over
  the rows of a list of an aggregate `deferrable initially deferred`.
  Without it, moving or removing a line failed, because Hibernate updates
  the rows one by one. In an existing project, a migration drops the
  constraint and adds it again with those words.

## [0.3.0] - 2026-12-21

### Added

- Skills work on a service that lives in a folder of a larger git
  repository (a monorepo), without generating the monorepo
  ([ADR 0025](docs/adr/0025-a-skill-inside-a-monorepo-works-on-its-service.md)).
  A project is inside a larger repository when the folder of its
  `horreo.toml` is not the root of its git repository; otherwise
  nothing changes. Built with two Kafka services, a publisher and a
  consumer, children of a parent POM at the root, run together from a
  root `compose.yaml`; not built with RabbitMQ, Keycloak or the
  collector there, nor with more than two services.
- `add-container-setup` inside a monorepo writes the service's
  `Dockerfile` (built from the repository root when `pom.xml` inherits
  from a parent POM there, with a `Dockerfile.dockerignore` next to it)
  and no `compose.yaml`; it gives the blocks for the root one: the
  application under its own name and host port, its own database and
  one broker. Its verification only builds the image.
- `add-github-actions` inside a monorepo writes nothing and leaves the
  git index alone; it gives a workflow of the service's own for the
  root, filtered by `paths`, and the Dependabot entries for its folder.
  Neither workflow has run on GitHub.
- Where a version goes when `pom.xml` inherits from a parent POM in the
  repository (the parent's `dependencyManagement` or `pluginManagement`,
  the service without a version), which wrapper runs the build when the
  service has none, and which `.mvn/` a setting goes in, written once
  in the shared `versions.md`.
- `horreo_manifest.py` and `horreo_detect.py` find `horreo.toml` in the
  current folder or above it, up to the git repository root; from a
  folder with none above and several below they list them and say how
  to choose. `horreo_detect.py` reads a chain of local parent POMs up
  to `spring-boot-starter-parent`; a parent not on disk is a blocker.

### Changed

- `generate-event-handler` and `add-messaging-consumer` take the
  destination, the type string and the fields of an event from the
  publisher's AsyncAPI document given by path, the contract as the user
  states it, or a sample message; with none of them they ask and stop
  instead of guessing.
- The image the verification of `add-github-actions` builds is tagged
  `horreo-verify/<project>:<timestamp>`, and only that tag is removed,
  so it cannot replace an image of another project.

### Fixed

- Outside a git repository the scripts look for `horreo.toml` only in
  the current folder; `horreo_detect.py` reports a cycle of local parent
  POMs and a parent `pom.xml` that is not valid XML as blockers.
  `add-cqrs`, `add-container-setup`, `add-github-actions` and
  `upgrade-java-spring-boot` carry the shared references their
  conventions name, `add-persistence` writes the nearest wrapper in a
  nested service's README, and `mvnw.cmd` keeps its CRLF line endings.

## [0.2.0] - 2026-12-21

### Added

- `generate-use-case` and `generate-endpoint` write reads and removals:
  a read of one resource (`GET /things/{id}`), a list answered as an
  array (`GET /things`) and a removal (`DELETE /things/{id}`, `204`,
  `404` when it does not exist, `409` when a rule refuses), on
  `hexagonal` with `cqrs`, `layered` and `vertical-slice`. A list with
  a required query parameter was built on `hexagonal` only, and a
  removal refused with `409` on `vertical-slice` only. Not built on
  `hexagonal` without `cqrs` or inside a module; lists are not paged.
  `generate-endpoint` also maps a broken constraint of a path parameter
  (`ConstraintViolationException`) to `400`, built on `vertical-slice`
  only.
  [ADR 0021](docs/adr/0021-removals-load-first-and-lists-are-arrays.md)
  records the semantics.
- `generate-migration` renames and drops columns. When the service is
  stopped during the deploy, a column or a table is renamed and a
  column dropped in one step; when the previous release keeps running,
  a column is renamed in four releases (expand, switch, stop writing,
  contract), one per run of the skill, each with a green build. The
  four releases were built on `hexagonal` and `layered`; the one-step
  column rename on `layered` and `vertical-slice`, the table rename on
  `vertical-slice` only, the one-step drop on `layered` and
  `vertical-slice`. Also built, on `layered` only: an optional column,
  an index, a `check`, a longer `varchar`, and an optional column made
  required and back. A migration that moves or rewrites existing values
  now gets a migration test that applies it to rows inserted before it
  (`ScratchSchema`). Not built, among others the reference lists:
  dropping a table, narrowing a type, widening a number, a table
  renamed under a rolling release, a removal on its own under a
  rolling release, a one-step rename or drop on `hexagonal`, the four
  releases on `vertical-slice`, `modular-monolith`.
  [ADR 0022](docs/adr/0022-a-rolling-rename-takes-four-releases.md)
  records why a rolling rename takes four releases.
- `generate-domain-event` is built on `layered` and `vertical-slice`
  with Kafka: the service or handler tells a publisher component
  (`<Aggregate>Events`) what happened, and it appends the integration
  event to the outbox. First and second event of a model class on
  both; on `vertical-slice` the second came from a second feature and
  moves the publisher to `shared`. The reference now has full listings
  for both bases, the AsyncAPI type table and the first event on a
  document that has no channels yet (run on `layered` only). Not built:
  a project without `rest-api`, an operation whose model
  method takes the time, a second event from the feature that owns the
  publisher.
- RabbitMQ on `layered` and `vertical-slice`. `add-messaging-publisher`
  and `add-messaging-consumer` were built with `broker = "rabbitmq"` on
  both: the outbox and its relay to one topic exchange per service, a
  queue per source (per feature on `vertical-slice`) with its binding,
  the inbox, the retries and a dead-letter queue. `generate-domain-event`
  and `generate-event-handler` were built with RabbitMQ too: on
  `layered`, the first event of the service and a second event of a
  source already read; on `vertical-slice`, a second event from a
  second feature and a listener with its own queue on a new source. The
  references have the full RabbitMQ tests (one reads the message from
  the broker, one delivers an event twice and reads the dead letter)
  and say that a dead letter logs two `WARN` lines with RabbitMQ.
  `messaging.md` names the queues, the dead-letter destinations, the
  `EVENTS` constant and the AsyncAPI channels of RabbitMQ. Not built:
  on `layered`, the publisher applied together with its first event, a
  second published event, a consumer in a project that does not
  publish, and a listener for a new source through
  `generate-event-handler`; on `vertical-slice`, a second feature on a
  source another feature already reads; RabbitMQ in the generators on
  `hexagonal`, inside a module and for `add-saga`.
- A Kafka consumer and scheduled jobs inside the modules of a
  `modular-monolith`. `add-messaging-consumer` was built with Kafka in a
  module whose base is `layered` and in one whose base is
  `vertical-slice`: the inbox, the reader, the retries and one
  dead-letter topic per source exist once in the application's
  `shared.messaging`, and the module has the listener, with the module
  in its inbox consumer and in its consumer group. Its reference has
  the full Kafka configuration class and a module's integration test,
  which recognises the module's dead letter by the consumer group
  header. `add-scheduled-jobs` was built in the same two modules:
  ShedLock once in `shared.config`, the job in the module with the
  module in its lock and in its configuration key, a Mockito test for a
  job that calls a class, and an integration test that runs the job
  through its bean and finds the lock row. Built only by hand in a
  spike: two modules reading the same topic, the per-module part on a
  project where the add-on already was, and a job in a hexagonal
  module. Not built inside a module: RabbitMQ, a consumer in a
  hexagonal module, a second source, a project that also publishes,
  a project with nothing to consume yet,
  projections (built later, see the next entry); `add-persistence` was
  not applied to a vertical-slice
  module (its start state was written by hand).
  [ADR 0023](docs/adr/0023-the-application-owns-the-inbox-a-module-its-identity.md)
  records where the shared pieces live and how modules are told apart.
- `add-projections` on `vertical-slice` and inside the modules of a
  `modular-monolith`, with Kafka. On `vertical-slice` the store, its
  change and its views live in `shared.<projection>`, one feature keeps
  the projection with its own listener, consumer group and projector,
  and each query is a feature; a test that counted inbox rows without
  naming the consumer has to name it. Inside a modular monolith a
  projection was built in a layered module (projector in
  `service.projection`, store with its change and its row in
  `repository`, query service in `service.query`, fed by the module's
  listener) and in a vertical-slice module (a new feature of the
  module, the store in the module's own `shared`), with the table named
  after the module. In the layered module the projection was then also
  fed by a public event of another module, through an
  `@ApplicationModuleListener` and without an inbox. The reference has
  the full listings of both bases and their tests, and a second rule on
  `layered` (projections do not depend on command services). `cqrs` was
  put in the three start states by hand. Not built: `layered` as the
  base of a project, a hexagonal module, RabbitMQ on these bases, a
  projection fed by a source that nothing reads yet, module events
  feeding a vertical-slice module or a project without
  `messaging-consumer`, and, on these bases, the add-on applied before
  its first projection.
- Automated evals for `claude plugin eval` in `evals/automated/`: five
  cases of `scaffold-project` and `add-persistence`, with scripts that
  build their starting state, and a test of the suite's shape.
- Four automated evals of the generators: `generate-aggregate` with and
  without persistence, `generate-use-case` on a layered service and
  `generate-endpoint` refusing a project without `rest-api`.
- Eight automated evals of the other generators: `generate-domain-event`,
  `generate-event-handler`, `generate-migration` and `generate-tests`,
  each with a case that writes and one that stops or asks first.
- Twelve automated evals of the add-on skills `add-rest-api`, `add-cqrs`,
  `add-messaging-publisher`, `add-messaging-consumer`, `add-projections`
  and `add-scheduled-jobs`: for each, one case that applies the add-on
  and one that stops (already applied, a required add-on missing, or
  waiting for confirmation).
- Thirteen automated evals of the remaining add-on skills: `add-auth`,
  `add-observability`, `add-container-setup`, `add-github-actions`,
  `add-event-sourcing` and `add-saga`. For each, one case that applies
  it and one or two that stop (already applied or already written, a
  required add-on missing, a base or a broker that is not supported).
- Eight automated evals of the lifecycle skills `adopt-project`,
  `verify-architecture`, `document-architecture` and
  `upgrade-java-spring-boot`, measured without a build. Every one of the
  25 skills now has at least one automated case.
- Example `java-hexagonal-checkout`: an event-sourced `Checkout` and a
  fulfilment saga over Kafka, with cqrs, persistence, rest-api and both
  messaging add-ons, built entirely by an agent from copies of the
  skills. CI now builds `event-sourcing` and `saga`; they stay
  experimental until the gaps in the roadmap are built.
- Example `java-clean-billing`: `hexagonal` with the `clean` naming,
  `persistence` and `rest-api`, built entirely by an agent from copies
  of the skills and verified in CI.
- `horreo-version` in `horreo.toml`: the horreo release the project was
  created or adopted with. `scaffold-project` writes it with the new
  `stamp` command and `adopt-project` proposes it; other skills leave it
  alone. Optional, so existing manifests stay valid.
- `tools/check_external.py` and the weekly `weekly-external-checks`
  workflow: they fail when an external link of the documentation is broken
  or a pinned GitHub Action has a newer major version. Not part of
  `tools/check.sh`, which stays offline.
- Triggering evals in `evals/triggering/`: 44 prompts that check which
  skill the agent chooses in its first turns, and nothing else. One
  plain request per skill, 11 that neighbouring skills compete for and 8
  that no skill is for. `tools/triggering_cases.py` renders them from
  `evals/triggering/cases.toml`.

### Changed

- Every skill ends with three to five short lines of one sentence each,
  with nothing before or after them. The automated evals found the
  summaries of `scaffold-project` running to several paragraphs.
- Maven 3.10.3 in the generated wrapper and in the examples.

### Fixed

- An operation without a response body (`204`) no longer answers `406`
  to a request that accepts only `application/json`. The interface
  generated from the contract serves a request only if its `Accept`
  header matches a media type the contract lists for the operation, and
  such an operation listed only the `application/problem+json` of its
  errors; the `406` also replaced its `404` and `409`. The shared error
  responses that `add-rest-api` and `add-auth` write now list
  `application/json` next to `application/problem+json`, and
  `generate-endpoint` adds the entry to a contract that lacks it before
  adding such an operation. Problem details are still sent as
  `application/problem+json`, and a request that accepts neither media
  type is still answered `406`. This replaces the known limit of
  `generate-endpoint`; its web tests gain two requests that accept only
  `application/json`. Changed in the contracts and web tests of
  `java-hexagonal-orders`, `java-hexagonal-checkout` and
  `java-clean-billing`; the contracts of the other examples, which have
  no such operation, still list one media type. Built on `hexagonal`
  only.
- A path parameter that breaks a constraint of the contract (`minLength`,
  `maxLength`, `pattern`) is answered `400` as a problem detail instead
  of failing with an unresolved `ConstraintViolationException`.
  `add-rest-api` now always writes the `invalidParameter` method of
  `ProblemDetailsHandler` (in a `modular-monolith`, in the handler of
  `shared.web`), and `generate-endpoint` adds it to a handler that lacks
  it. The detail names the operation, the parameter and the constraint
  (`getStock.sku: size must be between 1 and 64`). Added, with web
  tests, to `java-vertical-slice-inventory` and
  `java-modular-monolith-shop`, whose `getStock` now lists `400`; the
  handlers of the other examples, which have no constrained parameter,
  do not have the method. Not built on `layered`, nor for a query
  parameter. The handler listing of `add-rest-api` now names its method
  `orderNotFound`, as `generate-endpoint` names them; the examples keep
  their method names.
- A use case that creates something unless it exists no longer fails
  when two deliveries arrive at the same moment. `generate-use-case`
  described it as a check followed by a save, and the second of two
  concurrent calls broke the key with a
  `DataIntegrityViolationException`. It now writes one
  `insert … on conflict (<key>) do nothing` behind a `saveIfAbsent` of
  the repository port (`hexagonal`) or an `insertIfAbsent` of the
  repository interface (`layered`), with a test that makes two calls at
  the same moment. `generate-event-handler` tells the user when the use
  case behind a module event still checks and then saves. Fixed in the
  examples that had it: `RequestPaymentService` of
  `java-modular-monolith-shop` and `PrepareShipmentService` of
  `java-hexagonal-shipping`. Not built on `vertical-slice`, for an
  aggregate with child rows or a `@Version`, or for an event-sourced
  aggregate. Not changed: the check that refuses a duplicate with an
  exception, and the start of a saga in `add-saga`, whose reference now
  lists it as a known limit.
  [ADR 0024](docs/adr/0024-create-unless-it-exists-is-one-statement.md)
  records the decision.
- `horreo_detect.py` no longer reports the `scheduling` package of a
  layered base as stray, and `layouts.md` lists it; `layouts.md` also
  says that the `shared.messaging` and `shared.config` of an add-on
  reference are the application's inside a vertical-slice module.
- `horreo_detect.py drift` no longer reports the `messaging` package
  that the messaging add-ons write in a `layered` project as stray; the
  layout reference lists it.
- `generate-aggregate` names `add-persistence` in its summary when
  nothing stores the aggregate yet, as its eval expects.
- `generate-tests` stops after listing the classes of a broad request,
  even when asked for all of them, instead of writing the tests.
- `add-rest-api`, `add-messaging-publisher` and `add-messaging-consumer`
  name the generator for one more piece when the add-on is already
  applied, and `add-messaging-publisher` says why it needs
  `persistence` and names `add-persistence`, as their evals expect.
- `add-saga` names `add-messaging-publisher` or `add-messaging-consumer`
  when it stops because that add-on is missing, as its eval expects.
- `add-event-sourcing`, `add-projections` and `add-scheduled-jobs` name
  the `add-*` skill of each requirement they stop for, and
  `add-scheduled-jobs` says why it needs `persistence`, like the other
  add-on skills.
- Graders of seven automated evals that could not tell a right reply from
  a wrong one (a bare `already`, `only` or `get`, a path the skill never
  writes) are stricter, and two rows and a note of the eval table no
  longer claim more than their graders check.
- `add-messaging-consumer` says why it needs `persistence` and names
  `add-persistence` when it stops for it, like `add-messaging-publisher`
  and `add-scheduled-jobs`.
- Three automated evals whose grader of the reply passed on the opposite
  claim ("currently on 4.2.0, which is not the latest", "only part of
  the manifest matches the code", "no workflow exists yet") have a
  narrow `llm` grader next to it, and two of the patterns are stricter.
  `says-complete` of `add-container-setup/04-container-files-complete`
  is stricter too; it took four passes to get three runs of three.
- Skill text found wrong while building `java-hexagonal-checkout`: the
  end-to-end test body of `generate-endpoint`, one migration each for
  ShedLock, the outbox and the inbox, the broker test setup of a
  publisher with no events yet, and the consumer tests the saga's
  listener makes due.
- Skill text found wrong while building `java-clean-billing`: the
  empty contract of `add-rest-api`, how `generate-endpoint` fills it and
  names its end-to-end test, the imports of `UseCaseConfiguration`, and
  the README run command after `add-persistence`.
- The examples build retries Maven Central's HTTP 429 responses longer
  and runs at most three examples at once.
- `bump_version.py` now changes both versions in the Maven distribution
  URL.
- The persistence tests the skills write now prove the mapping. The
  adapter test listed by `generate-aggregate` and `generate-tests` on
  `hexagonal` saved and read back inside one transaction: `findById`
  returned the entity just saved, no `insert` reached PostgreSQL, and
  the test passed with a broken mapping. Seen on
  `java-hexagonal-orders`: with a column left out of the `insert`, its
  three tests that read with `findById` passed and only the one that
  runs a query, which flushes first, failed; with a value written
  differently from how it is read, all four passed, also with a flush
  and no clear. The listings now call `flush()` and `clear()` on a
  `TestEntityManager` after every save that is read back, and the
  hexagonal test of `add-persistence`, which had no body, shows them
  too. The layered listing of `add-persistence`
  clears after `saveAndFlush`, as the one of `generate-aggregate`
  already did; `generate-use-case` says the same for the tests of a
  view; `add-event-sourcing` keeps the calls, so that the view its
  projector writes through JPA reaches the database in the repository
  test. Changed in the persistence tests of the seven examples; none of
  them failed afterwards, so no mapping defect was found. A cold run of
  `generate-aggregate` was built on `hexagonal` and `layered`; the
  listings of the other skills were not run again by an agent. Not
  changed: tests of adapters that use `JdbcClient` (projections, sagas),
  which have no persistence context, and the service and handler tests
  of `layered` and `vertical-slice`.
- `generate-aggregate` names the order column of a collection table
  once. Its entity listing said `@OrderColumn(name = "line_number")`
  while its table rules say `position`; written as listed, schema
  validation stops the application ("missing column [line_number] in
  table [order_line]"). The listing now says `position` and that the
  name is the one in the migration. `java-hexagonal-orders`, the only
  example with `line_number`, uses `position` too: its initial
  migration was edited in place.
- The listings of `add-auth` compile against what the other skills
  generate. Pasted into a project generated cold with the current
  skills, three of them did not: the role check named the request
  `StockCountRequest` where `generate-endpoint` names it
  `CountStockRequest` ("cannot find symbol"); the web test stubbed with
  `StockItem.restore("MUG-1", …)` where `generate-aggregate` wraps a
  natural key in a record ("String cannot be converted to Sku"); and
  `AccessTokens` was package-private, so the end-to-end test of one
  module, which `add-rest-api` puts in the module's test package, could
  not use it ("not public in …; cannot be accessed from outside
  package"). The role check now says `CountStockRequest`, as does the
  `vertical-slice` endpoint listing of `add-rest-api`; the web test
  listing shows only the request and leaves the stubbing to the types
  the project has; `AccessTokens` and its `bearer` are `public`, and the
  reference says that an end-to-end test stays in its package and
  imports the two Keycloak test classes when that is not the base
  package. `java-modular-monolith-shop`
  and `java-vertical-slice-inventory` rename the schema to
  `CountStockRequest`, and the monolith makes `AccessTokens` public.
  The monolith keeps its plain `String` SKU.
- `use-case-wiring.md` registered a query under its `cqrs` name
  (`GetOrderQuery`) with the repository. Its listing now shows the form
  without `cqrs` (`GetOrderUseCase` with `OrderRepository`, as in
  `java-modular-monolith-shop`) and a second one says that with `cqrs`
  the port is `<Name>Query` and its class takes the read port
  (`OrderViews`, as in `java-hexagonal-orders`).
- `conventions.md` said every use case is tested with in-memory fakes.
  That is the `hexagonal` base; the tables of `generate-use-case` and
  `generate-tests` test a `layered` service and a `vertical-slice`
  handler against the database in a container, and the row now says so.
- `add-persistence` gave two rules for `UseCaseTransactions` in a
  `modular-monolith` with no use cases yet: skip it (section 6) and
  create it in `shared.transaction` (section 8). It is created with the
  add-on, and section 6 points there; only wrapping the beans waits for
  the first use case.
- `generate-domain-event` says how a closed set of values and a constant
  are declared in the AsyncAPI document: the name of an enum is
  `{ type: string, enum: […] }`, where the table said `{ type: string }`,
  and a field with one value takes `const`. `messaging.md` says the same
  and when the envelope's `source` may be a `const` (a document that
  only publishes). Nothing in the build reads the document, so this
  was not executed.
- The service test of `generate-use-case` on `layered`
  (`redeemsAnExistingCoupon`) read the coupon back from the persistence
  context. It now calls `flush()` and `clear()` first, as the removal
  test next to it did; it is one of the service tests the entry on the
  persistence tests above left unchanged. Tried on the same shape in `java-layered-catalog`
  (`ProductService.changePrice`): with a column made `updatable = false`
  the test as it was passed and the new one fails; with `clear()` alone
  the test fails on a correct mapping, because the pending update is
  discarded.

## [0.1.0] - 2026-12-15

First release. Java 25 and Spring Boot 4.2 only.

### Added

- The `horreo.toml` manifest (schema 1) and a catalog of bases and
  add-ons with their compatibility rules, validated by
  `horreo_manifest.py`.
- Bases: `layered`, `hexagonal` (namings `ports-and-adapters`, `clean`,
  `onion`), `vertical-slice` and `modular-monolith`.
- Project skills: `scaffold-project`, `adopt-project`,
  `verify-architecture`, `document-architecture` and
  `upgrade-java-spring-boot`.
- Add-on skills, stable: `add-cqrs`, `add-persistence`, `add-rest-api`,
  `add-messaging-publisher`, `add-messaging-consumer`,
  `add-projections`, `add-scheduled-jobs`, `add-auth` and
  `add-observability`; experimental: `add-event-sourcing` and
  `add-saga`. Plus `add-container-setup` and `add-github-actions`.
- Generators: `generate-aggregate`, `generate-use-case`,
  `generate-endpoint`, `generate-domain-event`,
  `generate-event-handler`, `generate-migration` and `generate-tests`.
- Five example projects built in CI, test cases for every skill under
  `evals/`, architecture pages per base and add-on, and ADRs.
- Packaging as a Claude Code plugin marketplace.
- `tools/bump_version.py` changes a pinned Java version in every place
  that must agree, re-syncs the skill copies and lists mentions in prose
  left to review.

[Unreleased]: https://github.com/Corobo/horreo/compare/v0.7.0...HEAD
[0.7.0]: https://github.com/Corobo/horreo/releases/tag/v0.7.0
[0.6.0]: https://github.com/Corobo/horreo/releases/tag/v0.6.0
[0.5.0]: https://github.com/Corobo/horreo/releases/tag/v0.5.0
[0.4.0]: https://github.com/Corobo/horreo/releases/tag/v0.4.0
[0.3.0]: https://github.com/Corobo/horreo/releases/tag/v0.3.0
[0.2.0]: https://github.com/Corobo/horreo/releases/tag/v0.2.0
[0.1.0]: https://github.com/Corobo/horreo/releases/tag/v0.1.0
