create table budget(
    id bigint not null primary key auto_increment,
    user_id bigint not null,
    group_id bigint not null,
    start_date date null,
    end_date date null,
    date_range varchar(255) not null,
    date_range_amount int not null,
    budgeted double(20, 5) not null,
    index budget_user_id (user_id),
    index budget_group_id (group_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
