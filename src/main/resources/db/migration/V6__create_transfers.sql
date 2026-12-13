create table transfers
(
    id              uuid primary key,
    sender_id       uuid          not null references users (id),
    recipient_id    uuid          not null references users (id),
    amount          numeric(15, 2) not null check (amount > 0),
    idempotency_key varchar(100)  not null,
    ledger_entry_id varchar(100)  not null,
    created_at      timestamptz   not null
);

create unique index transfers_sender_key_key on transfers (sender_id, idempotency_key);
create index transfers_sender_created_idx on transfers (sender_id, created_at);
