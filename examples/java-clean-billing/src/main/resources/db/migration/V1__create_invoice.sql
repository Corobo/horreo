create table invoice (
    id          uuid        primary key,
    customer_id uuid        not null,
    amount      bigint      not null check (amount > 0),
    currency    varchar(3)  not null,
    status      varchar(32) not null check (status in ('ISSUED', 'PAID'))
);
