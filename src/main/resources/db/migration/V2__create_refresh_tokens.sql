create table refresh_tokens
(
    id         uuid primary key,
    user_id    uuid        not null references users (id),
    family_id  uuid        not null,
    token_hash varchar(64) not null,
    created_at timestamptz not null,
    expires_at timestamptz not null,
    revoked_at timestamptz
);
