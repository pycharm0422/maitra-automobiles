-- A customer who collects the vehicle at the store gives no address.
alter table bookings
  add column at_store boolean not null default false,
  alter column address drop not null,
  alter column city    drop not null,
  alter column state   drop not null,
  alter column pincode drop not null,
  add check (at_store or (address is not null and city is not null and state is not null and pincode is not null));
