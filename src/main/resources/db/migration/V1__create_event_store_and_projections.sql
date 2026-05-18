create table event_store (
    id uuid primary key,
    aggregate_type varchar(100) not null,
    aggregate_id uuid not null,
    sequence_number integer not null,
    event_type varchar(100) not null,
    event_version integer not null,
    occurred_at timestamp with time zone not null,
    payload text not null,
    constraint uq_event_store_aggregate_sequence unique (aggregate_id, sequence_number)
);

create index idx_event_store_aggregate on event_store (aggregate_id, sequence_number);
create index idx_event_store_event_type on event_store (event_type);

create table orders_projection (
    order_id uuid primary key,
    customer_name varchar(255) not null,
    delivery_address varchar(255) not null,
    status varchar(50) not null,
    courier_id varchar(255),
    courier_name varchar(255),
    placed_at timestamp with time zone,
    preparation_started_at timestamp with time zone,
    picked_up_at timestamp with time zone,
    delivered_at timestamp with time zone,
    item_count integer not null,
    items_summary varchar(2000) not null,
    last_event_type varchar(100) not null,
    last_updated_at timestamp with time zone not null
);

create table order_event_history (
    event_id uuid primary key,
    order_id uuid not null,
    sequence_number integer not null,
    event_type varchar(100) not null,
    occurred_at timestamp with time zone not null,
    summary varchar(255) not null,
    payload text not null,
    constraint fk_order_event_history_order foreign key (order_id) references orders_projection (order_id)
);

create index idx_order_event_history_order on order_event_history (order_id, sequence_number);
