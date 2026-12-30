-- All money is in whole rupees.
create table users (
  id            bigint generated always as identity primary key,
  email         text not null unique,
  name          text,
  role          text not null default 'CUSTOMER' check (role in ('CUSTOMER', 'ADMIN')),
  created_at    timestamptz not null default now(),
  last_login_at timestamptz not null default now()
);

create table login_codes (
  id         bigint generated always as identity primary key,
  email      text not null,
  code_hash  text not null,
  ip         text not null,
  attempts   int not null default 0,
  expires_at timestamptz not null,
  used_at    timestamptz,
  created_at timestamptz not null default now()
);
create index on login_codes (email, created_at);
create index on login_codes (ip, created_at);

create table vehicles (
  id           bigint generated always as identity primary key,
  name         text not null,
  brand        text not null,
  category     text not null check (category in ('HATCHBACK','SEDAN','SUV','MPV','MOTORCYCLE','SCOOTER','COMMERCIAL')),
  fuel         text not null check (fuel in ('PETROL','DIESEL','CNG','ELECTRIC','HYBRID')),
  transmission text not null check (transmission in ('MANUAL','AUTOMATIC')),
  model_year   int not null,
  km_driven    int not null default 0 check (km_driven >= 0),
  colour       text not null default '',
  description  text not null default '',
  price        bigint not null check (price > 0),
  deposit      bigint not null check (deposit > 0 and deposit <= price),
  stock        int not null check (stock >= 0),
  deleted_at   timestamptz,
  created_at   timestamptz not null default now(),
  updated_at   timestamptz not null default now()
);

create table vehicle_images (
  id           bigint generated always as identity primary key,
  vehicle_id   bigint not null references vehicles on delete cascade,
  content_type text not null,
  data         bytea not null,
  created_at   timestamptz not null default now()
);
create index on vehicle_images (vehicle_id);

create table cart_items (
  user_id    bigint not null references users on delete cascade,
  vehicle_id bigint not null references vehicles on delete cascade,
  added_at   timestamptz not null default now(),
  primary key (user_id, vehicle_id)
);
create index on cart_items (vehicle_id);

create sequence booking_number_seq start 1001;
create table bookings (
  id                bigint generated always as identity primary key,
  number            text not null unique,
  user_id           bigint not null references users,
  customer_name     text not null,
  phone             text not null,
  address           text not null,
  city              text not null,
  state             text not null,
  pincode           text not null,
  status            text not null default 'PENDING_PAYMENT'
                    check (status in ('PENDING_PAYMENT','EXPIRED','CONFIRMED','READY','DELIVERED','CANCELLED')),
  price_total       bigint not null,
  deposit_total     bigint not null,
  provider_order_id text unique,
  -- True while this booking has taken its vehicles out of stock.
  stock_held        boolean not null default false,
  hold_expires_at   timestamptz,
  -- Filled when a person must step in, for example a payment for a sold vehicle.
  attention         text,
  created_at        timestamptz not null default now(),
  paid_at           timestamptz
);
create index on bookings (user_id);
create index on bookings (status, hold_expires_at);

create table booking_items (
  booking_id   bigint not null references bookings on delete cascade,
  vehicle_id   bigint not null references vehicles,
  vehicle_name text not null,
  price        bigint not null,
  deposit      bigint not null,
  primary key (booking_id, vehicle_id)
);
create index on booking_items (vehicle_id);

create table payments (
  id          bigint generated always as identity primary key,
  booking_id  bigint not null references bookings,
  payment_id  text not null,
  status      text not null check (status in ('SUCCESS','FAILED')),
  amount      bigint not null,
  method      text,
  error       text,
  created_at  timestamptz not null default now(),
  unique (payment_id, status)
);
create index on payments (booking_id);

create table enquiries (
  id         bigint generated always as identity primary key,
  vehicle_id bigint references vehicles,
  user_id    bigint references users,
  name       text not null,
  phone      text not null,
  email      text,
  message    text not null,
  status     text not null default 'NEW' check (status in ('NEW','CONTACTED','CLOSED')),
  ip         text not null,
  created_at timestamptz not null default now()
);
create index on enquiries (ip, created_at);
