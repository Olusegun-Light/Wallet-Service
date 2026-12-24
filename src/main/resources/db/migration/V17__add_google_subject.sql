alter table users add column google_subject varchar(255);

create unique index users_google_subject_key on users (google_subject);
