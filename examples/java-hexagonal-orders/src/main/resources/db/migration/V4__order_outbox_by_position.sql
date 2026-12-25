alter table outbox_event add column position bigint generated always as identity;

drop index outbox_event_unpublished_idx;

create index outbox_event_unpublished_idx on outbox_event (position) where published_at is null;
