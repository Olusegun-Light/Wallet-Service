create table audit_events
(
    id          uuid primary key,
    actor       varchar(254) not null,
    action      varchar(60)  not null,
    outcome     varchar(10)  not null check (outcome in ('SUCCESS', 'FAILURE')),
    error_type  varchar(100),
    occurred_at timestamptz  not null
);

create index audit_events_occurred_at_idx on audit_events (occurred_at);
