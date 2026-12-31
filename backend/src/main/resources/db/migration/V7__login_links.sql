-- The link that is sent by email or WhatsApp signs the customer in, and works only with a fresh code. It has its own
-- token, so that nobody can turn an old one into the link of the QR code, which needs no login.
alter table bookings add column login_token text unique;
update bookings set login_token = replace(gen_random_uuid()::text, '-', '') where pay_token is not null;
