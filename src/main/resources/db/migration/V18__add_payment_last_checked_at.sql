alter table payment_intents add column last_checked_at timestamptz;

create index payment_intents_unsettled_created_idx on payment_intents (created_at)
    where status in ('PENDING', 'EXPIRED', 'CANCELLED');
