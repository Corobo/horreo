# 0033. The model says which values it refuses

Status: accepted

## Context

Generated models refused an invalid value with `IllegalArgumentException`
and the HTTP API answered every `IllegalArgumentException` with `400` and
its message. The JDK and the libraries raise the same exception for their
own reasons. A wrong address in the configuration was answered as a
mistake of the client, with that address in the body and nothing in the
log.

A text with the character U+0000 had the opposite problem. Java and JSON
accept it, PostgreSQL does not, and the request ended in a `500` although
only the client could correct it.

## Decision

**The model raises `InvalidValueException`**, a class of the project in
the package of the model, and the API maps only that one to `400`. It
extends `IllegalArgumentException`. In a modular monolith each module has
its own.

**The API refuses U+0000 in every text it receives**, in one class: a
Jackson deserializer for bodies and a converter for parameters and
headers.

**Projects generated before keep their way.** The skills look at what the
project does and follow it. The change is made only when the user asks
for it, in the whole project at once.

## Consequences

- An error of the service is a `500`, reaches the log and tells the
  client nothing about the inside.
- A value that the JDK parses needs a value object that translates the
  exception; without it, a bad value is a `500`.
- In a modular monolith, a value refused by another module is a `500`
  unless the module that calls it checks it or translates the refusal.
- A model has one more class, and a modular monolith one for each module.
- The mapper is shared, so a message with U+0000 in a text is refused as
  malformed too.

## Alternatives considered

- **Catching `IllegalArgumentException` in the controllers** while they
  read the request: the use case also creates aggregates, and their
  refusals would need the same in each operation.
- **Looking at which class raised the exception**: no new type, but the
  answer would depend on a stack trace.
- **A `pattern` in the contract for each text**: easy to forget, and
  noise in every contract.
- **Mapping the error of the database**: it arrives as the exception of
  any broken constraint, which must stay a `500`.
