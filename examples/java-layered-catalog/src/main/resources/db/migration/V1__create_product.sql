create table product (
    id          uuid         primary key,
    name        varchar(120) not null,
    price_cents bigint       not null check (price_cents >= 0)
);
