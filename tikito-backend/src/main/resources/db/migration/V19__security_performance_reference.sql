create table security_performance_reference(
    id bigint not null primary key auto_increment,
    security_id bigint not null
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
