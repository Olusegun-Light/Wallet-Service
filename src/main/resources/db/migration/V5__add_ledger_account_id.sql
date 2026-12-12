alter table users add column ledger_account_id varchar(64);

create unique index users_ledger_account_id_key on users (ledger_account_id);
