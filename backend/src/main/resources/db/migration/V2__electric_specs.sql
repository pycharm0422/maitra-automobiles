-- What scooter buyers compare. Empty for vehicles where it does not apply.
alter table vehicles
  add column range_km     int           check (range_km > 0),
  add column top_speed    int           check (top_speed > 0),
  add column battery_kwh  numeric(5, 2) check (battery_kwh > 0),
  add column charge_hours numeric(4, 1) check (charge_hours > 0);
