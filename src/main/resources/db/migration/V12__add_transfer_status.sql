alter table transfers add column status varchar(10) not null default 'COMPLETED'
    check (status in ('PENDING', 'COMPLETED', 'FAILED'));
alter table transfers add column failure_code varchar(60);
alter table transfers alter column ledger_entry_id drop not null;
