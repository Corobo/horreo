create table stored_event (
    position    bigint                   generated always as identity primary key,
    stream_type varchar(64)              not null,
    stream_id   varchar(255)             not null,
    version     bigint                   not null check (version > 0),
    type        varchar(255)             not null,
    payload     jsonb                    not null,
    occurred_at timestamp with time zone not null,
    stored_at   timestamp with time zone not null,
    unique (stream_type, stream_id, version)
);
