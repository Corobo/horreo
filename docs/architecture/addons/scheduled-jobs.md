# Add-on `scheduled-jobs`

Jobs that run on a timer and stay safe when the service runs on several
instances: each run takes a ShedLock lock stored in a database table,
so only one instance runs a job at a time.

```mermaid
sequenceDiagram
    participant A as Instance A
    participant B as Instance B
    participant Lock as shedlock table
    participant UC as Use case or service
    A->>Lock: take the lock for the job
    B->>Lock: take the lock for the job
    Lock-->>B: held by A, skip this run
    A->>UC: run the job
    A->>Lock: release the lock
```

A job holds no logic: it calls one use case or service method, which
owns the transaction. When the work is many independent things, it asks
for their ids and calls the use case once for each, so that one that
fails does not undo the others. If each one calls another system and that
system is down, the run ends early and the next one goes on. The outbox relay of
`messaging-publisher` is one of these jobs.

## Where it lives

| Base | Jobs |
|---|---|
| `hexagonal` | `<inbound adapters>.scheduling`, calling inbound ports |
| `layered` | `scheduling`, calling a service method; never a repository |
| `vertical-slice` | A `<Feature>Job` in the feature it runs |
| `modular-monolith` | The lock and scheduling configuration once in `shared.config`; the job in its module, as the base of the module (built in a `layered`, a `vertical-slice` and a `hexagonal` module, also next to a `messaging-publisher` applied together with it; not built yet in a project where `messaging-publisher` has already set ShedLock up in `shared`) |

A rule appended to `ArchitectureTest` keeps the scheduling and ShedLock
APIs inside the jobs.

## More

- Skill: [add-scheduled-jobs](../../../plugins/horreo/skills/add-scheduled-jobs)
- ShedLock setup: [java/shedlock.md](../../../shared/references/java/shedlock.md)
- Example: [java-hexagonal-orders](../../../examples/java-hexagonal-orders)
  cancels the orders still pending after the payment window, all in one
  transaction: it was written before the skill gave each its own
