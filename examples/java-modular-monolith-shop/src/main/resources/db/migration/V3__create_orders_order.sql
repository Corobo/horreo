create table orders_order (
    id          uuid primary key,
    customer_id uuid not null,
    placed_at   timestamp with time zone not null
);

create table orders_order_line (
    order_id         uuid    not null references orders_order (id),
    position         integer not null,
    sku              text    not null,
    quantity         integer not null,
    unit_price_cents bigint  not null,
    primary key (order_id, position)
);
