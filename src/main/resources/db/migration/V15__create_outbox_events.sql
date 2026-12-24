create table outbox_events
(
    id              uuid primary key,
    type            varchar(64)  not null,
    aggregate_id    uuid         not null,
    status          varchar(8)   not null check (status in ('PENDING', 'DONE', 'DEAD')),
    attempts        int          not null,
    next_attempt_at timestamptz  not null,
    last_error      varchar(500),
    created_at      timestamptz  not null,
    processed_at    timestamptz
);

create index outbox_events_due_idx on outbox_events (next_attempt_at) where status = 'PENDING';
