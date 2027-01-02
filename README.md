# Maitra Automobiles store

An online store for electric scooters and bikes. Customers pay a booking deposit or the full price online, or send an enquiry. They
settle any balance with the business directly. Admins manage vehicles, bookings, enquiries and payments from a dashboard.

- `backend/`: Spring Boot 4.2 on Java 21, with PostgreSQL, and RabbitMQ for emails
- `frontend/`: React with TypeScript and Vite

In production the server also serves the React pages, so there is one thing to host.

## Run it on your computer

This works the same on Windows, Linux and Mac, with Intel, AMD or ARM processors. Install
[Docker Desktop](https://www.docker.com/products/docker-desktop/), or on Linux Docker Engine with Compose 2.24 or later.
On Windows, keep Docker Desktop on its normal setting, Linux containers.

### To test the store

In a terminal, in this folder:

```
docker compose up --build
```

Open http://localhost:8080. It has 6 Ola scooters and 4 Ola bikes as samples, with Ola's photos, and a pretend payment screen. No accounts are needed.
Nothing is really emailed or texted, and every login code is `123456`.

To open the dashboard, log in with the admin mobile number `111111111` and the code `123456`. Then choose Admin.
The admin email `admin@example.com` works too.

| To | Run |
| --- | --- |
| Use the ready image, without building | `docker compose pull`, then `docker compose up` |
| Stop it and keep the data | `docker compose down` |
| Stop it and erase the data, including old samples | `docker compose down -v` |
| Use another port, such as 9000 | Put `STORE_PORT=9000` and `APP_BASE_URL=http://localhost:9000` in a file named `.env` |

The ready image needs only `docker-compose.yml`, not the rest of the code. To try your own test keys, put them in `.env`
too, using the names under "Settings for the live store". Git ignores that file.

### To change the code

Java, Maven and Node all run inside Docker, so you do not install them:

```
docker compose -f docker-compose.dev.yml up --build --watch
```

Open http://localhost:5173. Page changes in `frontend/` show at once. Server changes in `backend/src/` restart the server
by themselves, which takes a few seconds. This setup has its own database, separate from the one above.

If another PostgreSQL already uses port 5432, put `LOCAL_DB_PORT=5433` in `.env`.

To run the server tests while it is up, create their separate database once, then run them as often as you like:

```
docker compose -f docker-compose.dev.yml exec db createdb -U maitra maitra_test
docker compose -f docker-compose.dev.yml exec server mvn test
```

Four tests need a RabbitMQ that no store uses, and are skipped without one. GitHub runs them for every change to `main`.

Add `-Dtest=BookingServiceTest` to run one class. The website has its own tests in `frontend/tests`, which need no database:

```
docker compose -f docker-compose.dev.yml exec web npm test
```

### The published image

Every change to `main` is tested on GitHub and, if the tests pass, published as
`ghcr.io/pycharm0422/maitra-automobiles:latest` for both processor types.

## The four profiles

A Spring profile decides how the server behaves. Each has a file in `backend/src/main/resources/`.

| | dev | test | qa | prod |
| --- | --- | --- | --- | --- |
| For | Changing the code on your computer | The automated tests | People testing the store before launch | The live store |
| Login code | Always `123456` | Random | Random | Random |
| Email and SMS | Printed in the server log | Printed in the log | Printed in the log, or real email with `MAIL_MODE=resend` | Real email. SMS is off until an SMS company is connected |
| Admin number at first | `111111111` | `111111111` | `ADMIN_PHONE`, or else `111111111` | `ADMIN_PHONE` |
| Payments | Pretend, or Razorpay test keys | Pretend, or Razorpay test keys | Pretend, or Razorpay test keys | Razorpay |
| Sample vehicles | Yes | Yes | Yes | No |
| Yellow "Test store" line | Yes | Yes | Yes | No |

Docker uses dev. If no profile is chosen, the server uses prod. The server refuses to start with two profiles at once, or
with live Razorpay keys outside prod.

### To run each profile on your computer

| Profile | Run | Open |
| --- | --- | --- |
| dev | `docker compose -f docker-compose.dev.yml up --build --watch` | http://localhost:5173 |
| test | `docker compose -f docker-compose.test.yml up --build` | http://localhost:8081 |
| qa | `docker compose -f docker-compose.qa.yml up --build` | http://localhost:8082 |

Each has its own database, so they never mix and can run side by side. You can be logged in to each at the
same time.

In test and qa the login code is random. After asking for one, read it with this command, or with `qa` in place of `test`:

```
docker compose -f docker-compose.test.yml logs store | grep "login code"
```

### To open test or qa on your phone

1. Put the phone and the computer on the same Wi-Fi, one that you trust.
2. Put the line `OPEN_TO=0.0.0.0` in the file `.env`, then stop the store and start it again with the same command.
3. Find the computer's address: `ipconfig getifaddr en0` on a Mac, `ipconfig` on Windows (IPv4 Address), `hostname -I` on Linux.
4. Open `http://<that address>:8081` on the phone, or `:8082` for qa. Type `http://`, not `https://`.

If the page does not open, allow Docker in the computer's firewall. To scan the QR code of a payment request, open the dashboard
at that same address on the computer, because a phone cannot open `localhost`. Remove the line when you have finished.

In a GitHub codespace, no setting is needed. Open the Ports tab, copy the address of port 8081 and open it on the phone. A private
port asks for your GitHub login. A public port does not, so set it back to private when you have finished.

### To see Razorpay's own payment window

Without keys the store shows a pretend payment screen. To use Razorpay in its test mode, where no real money moves, make test
keys in Razorpay's dashboard and put these lines in a file named `.env`:

```
RAZORPAY_KEY_ID=rzp_test_...
RAZORPAY_KEY_SECRET=...
```

Then stop the store and start it again with the same command. The file works for dev, test and qa, and Git ignores it. To go
back to the pretend screen, add the line `PAYMENTS_MODE=demo`.

The server log says which one is on, and names a missing or refused key:
`docker compose -f docker-compose.test.yml logs store | grep -i "payments\|razorpay"`

To let testers open qa from anywhere, host the same image a second time with `SPRING_PROFILES_ACTIVE=qa`, its own
`APP_SECRET` and a separate database. Never point qa and prod at the same database. prod has no file here, because it runs
on a host, with `render.yaml`.

The fixed code works only in dev, even if someone sets it elsewhere. This repository is public, so never put a store in
the dev profile where other people can open it.

## Accounts

- Logging in and signing up are one step. One box takes an email or a mobile number, and the code that we send opens an
  account for someone new. A `+91`, `91` or `0` in front of a mobile number is removed.
- They can use a password or Google instead. A password is set in My account. The email or number that
  confirms it is added to the same account.
- The admin chooses email, mobile or both in the dashboard, under Settings. The store refuses a choice that would lock the
  admin out.
- An email or number is saved only after its code is right. My account lets people add the other one.
- The admin is whoever has the admin mobile number, or an email in `ADMIN_EMAILS`. An admin changes the number in the
  dashboard, under Settings, with a code sent to the new number. After that, `ADMIN_PHONE` is no longer used.
- The made-up number `111111111` can log in only because it is the starting number in the dev, test and qa profiles. Ten 1s
  work too.
- To connect an SMS company, implement `SmsSender` in the `sms` package and turn it on in `application-prod.yml`.

## Settings in the dashboard

An admin changes these under Admin > Settings, and they work at once, without a restart:

- **Login and sign-up:** email, mobile number or both.
- **Email:** the Gmail account that login codes and booking emails come from. See below.
- **Social pages:** the Facebook, Instagram and other links on the contact page.
- **Admin mobile number.**

### Sending email from Gmail

1. Turn on 2-Step Verification for the Gmail account.
2. Create an app password at https://myaccount.google.com/apppasswords.
3. In the dashboard, under Settings > Email, enter the address and the app password. The store sends a test email, and saves
   the account only if Gmail accepts it. The app password is stored encrypted with `APP_SECRET`.

Changing the Google account's password cancels its app passwords, so create a new one then. A new live store has nobody
logged in who could open the dashboard, so give it `GMAIL_ADDRESS` and `GMAIL_APP_PASSWORD`, or a Resend key, before it
starts. The free servers of some hosts block email ports, Render's included. Its paid ones do not.

## Emails about bookings

| When | The customer gets | Every address in `ADMIN_EMAILS` gets |
| --- | --- | --- |
| A payment arrives | The booking is confirmed, with what was paid and any balance | A new booking |
| The first payment of a booking fails | The reason, and where to try again | The reason, and the customer's number |
| Every morning at 9, Indian time | | The daily report |

Later failures of the same booking are recorded under Admin > Payments, but send no email.

**RabbitMQ** holds these emails until they are sent, so customers do not wait for the email company. A failed email is tried 12
times, five minutes apart. After that it stays in the queue `store.email.failed` for 30 days. Login codes do not go through
the queue, because they are needed at once.

The Docker files start RabbitMQ by themselves. Its own page shows the queues. Log in there with `maitra` and `maitra`:

| Started with | RabbitMQ's page |
| --- | --- |
| `docker-compose.yml` | http://localhost:15675 |
| `docker-compose.dev.yml` | http://localhost:15672 |
| `docker-compose.test.yml` | http://localhost:15673 |
| `docker-compose.qa.yml` | http://localhost:15674 |

On a host, set `RABBITMQ_URL` to the address of a RabbitMQ server. Without it, or when RabbitMQ cannot be reached, the store
sends each email directly and tries once. Give every store its own RabbitMQ or its own virtual host, or one store would send the emails of another.

**The daily report** lists the vehicles bought since the last report, and the number of pending enquiries. Each entry has the
person's name, with their phone number and email as far as they are known. An enquiry is pending until it is marked as
contacted or closed in the dashboard. If the server was off at 9, the report goes out within ten minutes of its next start. A
free Render server sleeps when nobody visits, so there the report waits for the first visitor after 9.

## How the code is organised

The server has one package for each part of the store: `vehicle`, `cart`, `booking`, `payment`, `enquiry`, `auth`, `mail`,
`sms`, `social` and `report`. It follows the SOLID principles:

- **Single responsibility.** Controllers handle web requests, services hold the rules, and repositories hold the SQL.
- **Open for extension.** A new payment company is a new `PaymentGateway`, a controller for its replies, and one entry in
  `frontend/src/payment/index.ts`. The booking rules do not change.
- **Substitution.** The demo and Razorpay gateways, and the logged and real emails, can stand in for each other.
- **Small interfaces.** The cart sees only `VehicleCatalog`. Only bookings use `VehicleStock`.
- **Depend on interfaces.** Bookings and the daily report use `EmailQueue`, never RabbitMQ, Gmail or Resend, and photos could move out of the database by
  replacing `PhotoStore`.

The movements on the pages are all in `frontend/src/motion.css` and `motion.ts`. To change the speed or remove one, edit it
there. They are off for people whose phone or computer is set to reduce motion. The change from one page to the next is in
`Pages.tsx`, and [Lenis](https://github.com/darkroomengineering/lenis) smooths the mouse wheel.

The logo is in `frontend/src/Logo.tsx`. The large photos on the home page and in the pop-up are in `frontend/src/photos/`, and
the photos of the samples are in `backend/src/main/resources/samples/`. All of them come from Ola's website.

Every function has a comment that says what it does and which other functions it calls. Keep it up to date when you change
the function. Constructors that only store what Spring gives them have none.

## Putting the store online

`render.yaml` describes the live store for [Render](https://render.com): a server and a PostgreSQL database in Singapore. In
December 2026 they cost about $13.30 a month before tax. The file itself creates nothing.

1. In Render, choose New > Blueprint, connect this repository and open the plan. Check the prices shown there.
2. Fill in the values it asks for, using the table below. Any that you do not have yet can stay empty and be added later
   under the server's Environment page. If Render insists on a value, type `later` and replace it.
3. Choose Deploy Blueprint. When it is ready, open the `onrender.com` address and check that the home page loads.
4. Under the server's Settings > Custom Domains, add your domain, and copy the records it shows to the company that sold you
   the domain. Then set `APP_BASE_URL` to the new address.

Later versions do not go live by themselves. When the tests for a change have passed on GitHub, open the server in Render and
choose Manual Deploy.

### A free copy for trying things out

`render-free.yaml` describes a second store on Render's free plan, for development and testing only.

1. Choose New > Blueprint, connect this repository, and write `render-free.yaml` as the Blueprint Path.
2. Check that the plan shows no cost, then choose Deploy Blueprint. The first start can take several minutes.
3. Log in with the admin number `111111111`. The code is on the server's Logs page: search for `login code`.

It uses the qa profile, with sample vehicles and pretend payments. To see Razorpay's window, add `RAZORPAY_KEY_ID` and
`RAZORPAY_KEY_SECRET` with test keys on the server's Environment page. Do not use the dev profile on the internet, because its
login code is always the same.

A free server sleeps after 15 minutes without visitors and cannot send email from Gmail. A free database expires after 30
days, and there can be only one.

## Settings for the live store

Set these on the host. Never put them in the code.

| Setting | What it is |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `APP_BASE_URL` | The store's address, such as `https://maitraautomobiles.in` |
| `APP_SECRET` | Random text of at least 32 characters |
| `ADMIN_EMAILS` | Admin emails, separated by commas. Booking alerts and the daily report go to them |
| `ADMIN_PHONE` | The admin's real mobile number at first. It can log in with a code once an SMS company is connected |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | The database. For Neon, also set `DB_PARAMS=sslmode=require` |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google sign-in. The button is hidden until both are set. In Google's console, allow the redirect `<store address>/login/oauth2/code/google` |
| `RABBITMQ_URL` | Optional. The address of RabbitMQ, such as `amqps://user:password@host/name`. CloudAMQP has a free plan |
| `GMAIL_ADDRESS`, `GMAIL_APP_PASSWORD` | Sending email from Gmail, until an admin enters an account in the dashboard |
| `RESEND_API_KEY`, `MAIL_FROM` | Another way of sending email, used when there is no Gmail account. The sender's domain must be verified in Resend |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | Razorpay. Start with test keys |
| `BUSINESS_PHONE`, `BUSINESS_EMAIL`, `BUSINESS_ADDRESS` | Shown in the footer and on the contact page |

In the Razorpay dashboard:

1. Turn on automatic capture. Without it, payments are returned to the customer.
2. Add a webhook to `<store address>/api/webhooks/razorpay` with the events `payment.captured` and `payment.failed`.

## Before opening the store

- Add the real vehicles. The prod profile starts without the samples. Their prices and
  figures come from Ola's website and Indian motoring sites in December 2026 and do not always agree, so check each one.
- Check that your dealer agreement lets you use Ola's logo and photos on your own website and in a public repository.
- Fill in every yellow "To confirm" note on the policy pages, in `frontend/src/pages/Policies.tsx`.
- Make one small real booking and refund it.

## How bookings work

- At checkout the customer chooses between the deposit, which the admin sets for each vehicle, and the full price. Razorpay lists
  limits for one payment of ₹1,00,000 by UPI and ₹5,00,000 by card or net banking. Your account can have a lower one, under
  Account & Settings > Transaction limits.
- Starting a booking takes the vehicle out of stock for 30 minutes, so two people cannot pay for the last one.
- A booking is confirmed only after Razorpay's signature is checked, from the browser or from the webhook.
- A booking has one Razorpay order, even when Pay is pressed on several phones at once, so Razorpay can refuse a second payment.
- A payment that arrives after the vehicle was sold, or a second payment for one booking, is flagged on the dashboard.
- Refunds are made in Razorpay's dashboard. Cancelling a booking here only puts the vehicle back on sale.

### Booking for a customer

Under Admin > Payment requests, an admin enters a customer's name, mobile number, vehicle, amount and payment type (UPI,
card, or net banking and wallets). An email is optional. The vehicle leaves the stock for 24 hours, and stays out once it is
paid. The customer can then pay in one of these ways:

- **In the showroom,** by scanning the QR code with their phone's camera, or on the admin's screen. On a computer, Razorpay's
  window shows a UPI QR code that any UPI app can scan. This needs no login. The payment registers the customer, or joins the
  booking to the account that already has their number or email.
- **Through a link in an email or WhatsApp message.** The link carries a one-time code (OTP), which the message also shows.
  Opening the link registers the customer if they are new, logs them in and shows their booking, where they pay. The link and
  its code work once, for 10 minutes. The admin can send a new one at any time, and that ends the earlier one. The first email
  goes out by itself. WhatsApp opens with the message ready and the admin presses Send, because sending without that needs
  the paid WhatsApp Business API.

A link logs the customer in to the account of the contact that it was sent to. A wrong email typed by an admin can therefore
never open the account of the customer's number. An admin's own number or email is refused.

The links work on the customer's phone only if the store is reachable from the internet, so not on `localhost` or a private
codespace port. In development the code is always `123456`.
