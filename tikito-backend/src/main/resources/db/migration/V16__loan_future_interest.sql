alter table loan_part add future_interest_amount double(20, 5) not null default 0;
alter table loan_value add interest_percentage double(20, 5) not null default 0;
