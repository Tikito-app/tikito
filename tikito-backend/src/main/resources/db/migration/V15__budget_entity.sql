create table budget(
    id bigint not null primary key auto_increment,
    user_id bigint not null,
    group_id bigint not null,
    name varchar(255) not null,
    start_date date null,
    end_date date null,
    date_range varchar(255) not null,
    date_range_amount int not null,
    budgeted double(20, 5) not null,
    index budget_user_id (user_id),
    index budget_group_id (group_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- move the budgets that were configured on a transaction group into the budget table
insert into budget(user_id, group_id, name, start_date, end_date, date_range, date_range_amount, budgeted)
select user_id, id, name, start_date, end_date, date_range, date_range_amount, budgeted
from money_transaction_group
where budgeted is not null
  and date_range is not null
  and date_range_amount is not null;

-- historical budget values now belong to a budget instead of a group
alter table historical_budget_value add budget_id bigint null;
update historical_budget_value h
    join budget b on b.group_id = h.group_id
set h.budget_id = b.id;
delete from historical_budget_value where budget_id is null;
alter table historical_budget_value modify budget_id bigint not null;
create index historical_budget_value_budget_id on historical_budget_value (budget_id);

-- the budget is no longer part of the group
alter table money_transaction_group
    drop column start_date,
    drop column end_date,
    drop column date_range,
    drop column date_range_amount,
    drop column budgeted;
