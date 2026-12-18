create table checkout_fulfilment_saga (
    checkout_id  uuid                     primary key,
    customer_id  uuid                     not null,
    amount_minor bigint                   not null check (amount_minor >= 0),
    currency     varchar(3)               not null,
    step         varchar(32)              not null
        check (step in ('RESERVING_STOCK', 'CHARGING_PAYMENT', 'COMPLETED', 'CANCELLED')),
    version      bigint                   not null,
    started_at   timestamp with time zone not null,
    updated_at   timestamp with time zone not null
);
