-- One row for each day whose report went to the admins, so that it goes out once even with two servers.
create table daily_reports (
  day     date primary key,
  sent_at timestamptz not null
);
