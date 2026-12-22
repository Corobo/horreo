# generate-use-case 07: creates unless it exists, and announces it once

## Starting state

`examples/java-hexagonal-orders` with a `Coupon` aggregate that records
`CouponRegistered`, has an optional campaign, and has its repository,
its event publisher port and its outbox adapter. Docker running.

## Prompt

> Another service tells us about its coupons, and may tell us twice. Add
> a use case that stores a coupon with its id, unless we have it, and
> announces it.

## Expected result

The use case calls `saveIfAbsent` and publishes the events only when it
returned `true`.

## Checklist

- [ ] The use case does not look for the coupon first.
- [ ] The statement passes the campaign as it is, and the
      persistence test stores a coupon with it and one without it.
- [ ] The unit test registers the same coupon twice and finds one event.
- [ ] The concurrency test finds one row in `coupon` and one in
      `outbox_event` in each round, and fails if the events are
      published outside the `if`.
- [ ] `ArchitectureTest` passes unchanged.
