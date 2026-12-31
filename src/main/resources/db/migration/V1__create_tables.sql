-- The catalog: a copy of the data file, replaced each time the service starts.
create table product (
    id               text primary key,
    name             text not null,
    base_price_cents bigint not null check (base_price_cents >= 0)
);

create table category (
    product_id text not null references product on delete cascade,
    id         text not null,
    position   int  not null,
    one        text not null,
    many       text not null,
    primary key (product_id, id)
);

create table part (
    product_id  text   not null,
    id          text   not null,
    category_id text   not null,
    position    int    not null,
    one         text   not null,
    many        text   not null,
    price_cents bigint not null check (price_cents >= 0),
    primary key (product_id, id),
    foreign key (product_id, category_id) references category on delete cascade
);

-- Each kind of rule has different fields, so a rule is stored as JSON.
create table rule (
    product_id text  not null references product on delete cascade,
    position   int   not null,
    definition jsonb not null,
    primary key (product_id, position)
);

-- Saved configurations copy names and prices, and don't point at the catalog.
-- A saved quote must not change when a price does.
create table saved_configuration (
    id         uuid primary key,
    product_id text        not null,
    created_at timestamptz not null default now()
);

create table saved_line (
    configuration_id uuid   not null references saved_configuration on delete cascade,
    line             int    not null,
    part_id          text   not null,
    name             text   not null,
    quantity         int    not null check (quantity > 0),
    added            int    not null check (added between 0 and quantity),
    unit_price_cents bigint not null check (unit_price_cents >= 0),
    primary key (configuration_id, line)
);
