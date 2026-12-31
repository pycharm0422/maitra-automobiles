-- An admin can ask someone for a payment. That booking has a secret link instead of an account, and gets an account
-- when it is paid.
alter table bookings
  alter column user_id drop not null,
  add column contact_email text,
  add column pay_token     text unique,
  add column pay_method    text check (pay_method in ('ANY', 'UPI', 'CARD', 'OTHER')),
  add check (user_id is not null or (pay_token is not null and paid_at is null));

-- Empty for a customer whom an admin registered and who has not logged in yet.
alter table users alter column last_login_at drop not null;
