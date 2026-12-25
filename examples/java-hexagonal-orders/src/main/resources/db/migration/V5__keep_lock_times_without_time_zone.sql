alter table shedlock
    alter column lock_until type timestamp,
    alter column locked_at type timestamp;
