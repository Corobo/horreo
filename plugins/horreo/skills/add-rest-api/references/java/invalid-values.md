<!-- synced from shared/references/java/invalid-values.md; do not edit -->
# Values the model refuses

A blank code or a negative amount breaks a rule of the model, and whoever
sent it can correct it. The model says so with an exception of its own,
and the HTTP API answers `400` with its message. Every other
`IllegalArgumentException` comes from the JDK, a library or the
configuration: it is an error of the service and stays a `500`, logged
and without details in the answer.

```java
package <package of the table>;

/**
 * A value the model refuses. The message states the rule and is safe to show to whoever sent the value.
 */
public class InvalidValueException extends IllegalArgumentException {

    public InvalidValueException(String message) {
        super(message);
    }
}
```

| Base | Package |
|---|---|
| `hexagonal` | The domain package of the project's `naming` |
| `layered` | `<base package>.model` |
| `vertical-slice` | `<base package>.shared.validation`, with a `package-info.java` |
| `modular-monolith` | Each module has its own, where the module's base says, because a module does not see the inside of another |

- **One per project (or module).** The first skill that needs it writes
  it; look for it before.
- **It extends `IllegalArgumentException`**, so code and tests that
  expect that one keep working.
- **Only the model raises it.** When the JDK or a library parses the
  value (`Currency.getInstance`, `URI.create`, the `valueOf` of an
  enum), the value object or the enum catches that exception and raises
  this one with the rule as its message.
- **State read back is not a value somebody sent**, and neither is a
  setting of the service. A check on either (a history without its first
  event, a class of the model whose value comes only from the
  configuration) raises any other exception.

**A project generated before this class existed** maps
`IllegalArgumentException` in its `ProblemDetailsHandler`. Keep its way:
new model code raises `IllegalArgumentException` too, and this class is
not added, so that the project says it in one way. A project without that
handler takes this class, and `add-rest-api` changes the rest of the
model when it is applied. If the user asks for the change, do it all at
once: add the class, raise it wherever the model raised
`IllegalArgumentException` for a value that somebody sends, and map it
instead in the handler. A place left behind would be a `500`.

- In a `modular-monolith`, add the class to each module, map it in the
  module's own handler and take `IllegalArgumentException` out of the one
  in `shared.web`.
- If the method that rebuilds stored state shares the checks of the
  creation, move them to the creation, or raise another exception there.
- A web test that answers `400` with a mock that raises
  `IllegalArgumentException` raises the new class instead.
