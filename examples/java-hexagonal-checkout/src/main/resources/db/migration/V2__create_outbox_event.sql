create table outbox_event (
    id           uuid                     primary key,
    type         varchar(255)             not null,
    subject      varchar(255)             not null,
    destination  varchar(255)             not null,
    payload      text                     not null,
    created_at   timestamp with time zone not null,
    published_at timestamp with time zone
);

create index outbox_event_unpublished_idx on outbox_event (created_at, id) where published_at is null;
