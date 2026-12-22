# Base `vertical-slice`

Code grouped by use case instead of by layer. Each package under
`features` holds one operation of the API, one reaction to an event or
one job, with its own types. What several features need lives in
`shared`.

```mermaid
flowchart LR
    subgraph features["Features"]
        feature_countstock["countstock"]
        feature_getstock["getstock"]
        feature_reservestock["reservestock"]
    end
    subgraph shared["Shared"]
        shared_messaging["messaging"]
        shared_stock["stock"]
        shared_web["web"]
    end
    feature_countstock --> shared_stock
    feature_getstock --> shared_stock
    feature_reservestock --> shared_messaging
    feature_reservestock --> shared_stock
```

Drawn by `horreo_diagram.py` from
[java-vertical-slice-inventory](../../../examples/java-vertical-slice-inventory).
There are no arrows between features: they may not depend on each other.

## Inside a feature

The feature package is the use case in lowercase (`countstock`), and its
classes carry the use case as a prefix:

| Class | Role |
|---|---|
| `<Feature>Endpoint` | Maps the HTTP request to the handler (with `rest-api`) |
| `<Feature>Listener` | Passes the event to the handler (with `messaging-consumer`) |
| `<Feature>Job` | Runs the handler on a schedule (with `scheduled-jobs`) |
| `<Feature>Handler` | The logic and its transaction boundary |
| `<System>Client` | Calls another service over HTTP (written by `generate-http-client`) |

A class starts in its feature and moves to `shared` when a second
feature needs it. Model classes in `shared` enforce their own
invariants, so a rule is written once however many features use it.
The HTTP contract is one OpenAPI document with one tag per feature, so
each feature gets its own generated interface
([ADR 0011](../../adr/0011-vertical-slices-by-use-case.md)).

## Rules in `ArchitectureTest`

- Features do not depend on each other.
- `shared` does not depend on any feature.
- Every class is in a feature, in `shared` or in the base package.

## More

- Layout in full: [java/layouts.md](../../../shared/references/java/layouts.md)
- Built by: [scaffold-project](../../../plugins/horreo/skills/scaffold-project)
