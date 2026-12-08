create table users
(
    id            uuid primary key,
    email         varchar(254) not null,
    password_hash varchar(100) not null,
    full_name     varchar(100) not null,
    role          varchar(20)  not null check ( role in ('CUSTOMER', 'ADMIN') ),
    created_at    timestamptz   not null
);

create unique index users_email_key on users (lower(email));