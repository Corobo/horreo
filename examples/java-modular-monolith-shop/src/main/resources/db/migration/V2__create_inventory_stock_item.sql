create table inventory_stock_item (
    sku      text primary key,
    on_hand  integer not null,
    reserved integer not null
);
