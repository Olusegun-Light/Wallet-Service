create table payment_intents
(
    id             uuid primary key,
    user_id        uuid           not null references users (id),
    amount         numeric(15, 2) not null check (amount > 0),
    reference      varchar(64)    not null,
    status         varchar(12)    not null check (status in ('PENDING', 'SUCCESSFUL', 'FAILED', 'EXPIRED')),
    failure_reason varchar(200),
    created_at     timestamptz    not null,
    expires_at     timestamptz    not null,
    completed_at   timestamptz,
    version        bigint         not null
);

create unique index payment_intents_reference_key on payment_intents (reference);
create index payment_intents_pending_expiry_idx on payment_intents (expires_at) where status = 'PENDING';
