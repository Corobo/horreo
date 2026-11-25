create table order_summary (
    order_id      uuid                     primary key,
    customer_id   uuid,
    total_cents   bigint,
    placed_at     timestamp with time zone,
    status        varchar(16)              not null,
    last_event_at timestamp with time zone not null
);
