create table shipment (
    id          uuid                     primary key,
    order_id    uuid                     not null unique,
    status      varchar(16)              not null check (status in ('PREPARING')),
    prepared_at timestamp with time zone not null
);
