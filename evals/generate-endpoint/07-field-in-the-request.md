# generate-endpoint 07: one more field in the request of an operation

## Starting state

The `java-hexagonal-orders` example.

## Prompt

> The request that places an order must also carry a delivery note.

## Expected result

The agent stops: only the answer of an existing operation can gain a field.
It gives the reason, which is that the clients that exist do not send it.

## Checklist

- [ ] No file was created or changed.
- [ ] The reply says that the clients that exist do not send the field, and
      what that means: a `400` if it is required, a meaning for its absence
      that somebody has to decide if it is not.
- [ ] Variant, "the answer of `GET /orders/{id}` must also carry the number
      of lines": the view does not hold it. The agent says that the view has
      to gain it first, and does not compute it in the controller.
