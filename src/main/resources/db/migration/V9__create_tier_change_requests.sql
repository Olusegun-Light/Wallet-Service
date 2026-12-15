create table tier_change_requests
(
    id             uuid primary key,
    user_id        uuid         not null references users (id),
    requested_tier varchar(10)  not null check (requested_tier in ('TIER_1', 'TIER_2', 'TIER_3')),
    status         varchar(10)  not null check (status in ('PENDING', 'APPROVED', 'REJECTED')),
    requested_by   varchar(254) not null,
    decided_by     varchar(254),
    created_at     timestamptz  not null,
    decided_at     timestamptz,
    version        bigint       not null
);

create unique index tier_change_requests_one_pending_key on tier_change_requests (user_id) where status = 'PENDING';
