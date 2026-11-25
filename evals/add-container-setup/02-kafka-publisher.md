# add-container-setup 02: Kafka publisher with an outbox

## Starting state

`examples/java-hexagonal-orders` (`cqrs`, `persistence`, `rest-api`,
Kafka `messaging-publisher`, `scheduled-jobs`) without container files.
Docker running.

## Prompt

> Containerise this service and give me a compose file to run it locally.

## Expected result

Compose with the application, PostgreSQL and Kafka. The application has
no health check (no `observability`), and the summary says so.

## Checklist

- [ ] `compose.yaml` has `postgres` and `kafka` services and no Keycloak
      or collector.
- [ ] `docker compose up --build --wait` succeeds.
- [ ] Placing an order through the API leaves an event on the orders
      topic (read it with `kafka-console-consumer.sh` inside the `kafka`
      container).
- [ ] `docker compose down -v` leaves nothing running.
