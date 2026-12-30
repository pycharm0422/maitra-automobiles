-- An account belongs to an email, a mobile number, or both. Each is saved only after a code has proven it.
alter table users
  alter column email drop not null,
  add column phone         text unique,
  add column password_hash text,
  add check (email is not null or phone is not null);

alter table login_codes rename column email to contact;

create table password_attempts (
  id         bigint generated always as identity primary key,
  contact    text not null,
  ip         text not null,
  created_at timestamptz not null default now()
);
create index on password_attempts (contact, created_at);
create index on password_attempts (ip, created_at);

-- INTEREST comes from the short form that opens after login. It has no question.
alter table enquiries
  add column kind    text not null default 'QUESTION' check (kind in ('QUESTION', 'INTEREST')),
  add column pincode text;

-- The store sells scooters and bikes only. Other vehicles are hidden, and past bookings keep their details.
alter table vehicles add column tagline text not null default '';
delete from cart_items where vehicle_id in (select id from vehicles where category not in ('SCOOTER', 'MOTORCYCLE'));
update vehicles set deleted_at = coalesce(deleted_at, now()) where category not in ('SCOOTER', 'MOTORCYCLE');
alter table vehicles add check (deleted_at is not null or category in ('SCOOTER', 'MOTORCYCLE'));
