create table stock_item (
    sku      varchar(64) primary key,
    on_hand  integer not null,
    reserved integer not null
);
