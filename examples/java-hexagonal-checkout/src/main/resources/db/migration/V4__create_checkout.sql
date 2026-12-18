create table checkout (
    id                  uuid primary key,
    customer_id         uuid not null,
    cancellation_reason text
);

create table checkout_line (
    checkout_id      uuid       not null references checkout (id),
    position         integer    not null,
    product_id       uuid       not null,
    quantity         integer    not null check (quantity >= 1),
    unit_price_minor bigint     not null check (unit_price_minor >= 0),
    currency         varchar(3) not null,
    primary key (checkout_id, position)
);
