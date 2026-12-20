-- Fractional amounts (crypto, fractional shares)
alter table security_transaction modify amount double(24, 8) null;
alter table security_holding modify amount double(24, 8) not null;
alter table historical_security_holding_value modify amount double(24, 8) not null default 0;

-- Per day external cash flow and profit, so performance can be calculated for any window and filter
alter table historical_security_holding_value add net_cash_flow double(20, 5) not null default 0;
alter table historical_security_holding_value add daily_profit double(20, 5) not null default 0;

create index idx_hshv_user_account_date on historical_security_holding_value (user_id, account_id, `date`);

-- The aggregated values are now calculated on request using the user's filter
drop table aggregated_historical_security_holding_account;
drop table aggregated_historical_security_holding_value;

-- The new columns need to be filled, so recalculate every holding
insert into job (`timestamp`, job_type, user_id, security_id)
select now(), 'RECALCULATE_HISTORICAL_SECURITY_VALUES', user_id, security_id
from security_holding
group by user_id, security_id;
