create table notifications
(
    id         uuid primary key,
    user_id    uuid         not null references users (id),
    message_id varchar(100) not null,
    text       varchar(200) not null,
    created_at timestamptz  not null
);

create unique index notifications_message_id_key on notifications (message_id);
create index notifications_user_created_idx on notifications (user_id, created_at desc);
