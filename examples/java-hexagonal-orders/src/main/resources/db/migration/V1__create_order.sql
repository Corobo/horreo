create table customer_order (
    id          uuid                     primary key,
    customer_id uuid                     not null,
    status      varchar(16)              not null check (status in ('PENDING', 'CANCELLED')),
    total_cents bigint                   not null check (total_cents >= 0),
    placed_at   timestamp with time zone not null
);

create index customer_order_pending_idx on customer_order (placed_at) where status = 'PENDING';

create table order_line (
    order_id         uuid        not null references customer_order (id) on delete cascade,
    line_number      integer     not null,
    sku              varchar(64) not null,
    quantity         integer     not null check (quantity > 0),
    unit_price_cents bigint      not null check (unit_price_cents >= 0),
    primary key (order_id, line_number)
);
