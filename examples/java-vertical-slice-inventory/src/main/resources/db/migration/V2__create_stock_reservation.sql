create table stock_reservation (
    order_id   uuid primary key,
    outcome    varchar(20)              not null,
    decided_at timestamp with time zone not null
);
