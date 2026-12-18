create table inbox_event (
    event_id    varchar(255)             not null,
    consumer    varchar(100)             not null,
    type        varchar(255)             not null,
    received_at timestamp with time zone not null,
    primary key (event_id, consumer)
);
