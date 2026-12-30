-- Things an admin can change while the store runs. Each has a starting value in the application settings.
create table store_settings (
  name  text primary key,
  value text not null
);

-- Every vehicle is electric, so the store no longer asks for the fuel or the gearbox.
alter table vehicles alter column fuel set default 'ELECTRIC', alter column transmission set default 'AUTOMATIC';
update vehicles set fuel = 'ELECTRIC', transmission = 'AUTOMATIC' where deleted_at is null;
