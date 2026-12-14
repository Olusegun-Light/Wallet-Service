alter table users
    add column kyc_tier varchar(10) not null default 'TIER_1'
        check (kyc_tier in ('TIER_1', 'TIER_2', 'TIER_3'));
