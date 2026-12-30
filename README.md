# Maitra Automobiles store

An online store for electric scooters. Customers pay a booking deposit online or send an enquiry, and settle the balance
with the business directly. Admins manage scooters, bookings, enquiries and payments from a dashboard.

- `backend/`: Spring Boot 4.2 on Java 21, with PostgreSQL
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

Open http://localhost:8080. It has 10 sample scooters and a pretend payment screen, and no accounts are needed.
Login codes are not emailed in this mode. They appear in the terminal, in a line starting with `EMAIL to`.

To open the dashboard, log in as `admin@example.com`, then choose Admin.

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

### The published image

Every change to `main` is tested on GitHub and, if the tests pass, published as
`ghcr.io/pycharm0422/maitra-automobiles:latest` for both processor types.

## How the code is organised

The server has one package for each part of the store: `vehicle`, `cart`, `booking`, `payment`, `enquiry`, `auth`, `mail`
and `report`. It follows the SOLID principles:

- **Single responsibility.** Controllers handle web requests, services hold the rules, and repositories hold the SQL.
- **Open for extension.** A new payment company is a new `PaymentGateway`, a controller for its replies, and one entry in
  `frontend/src/payment/index.ts`. The booking rules do not change.
- **Substitution.** The demo and Razorpay gateways, and the logged and real emails, can stand in for each other.
- **Small interfaces.** The cart sees only `VehicleCatalog`. Only bookings use `VehicleStock`.
- **Depend on interfaces.** Bookings use `EmailSender`, never Resend, and photos could move out of the database by
  replacing `PhotoStore`.

## Settings for the live store

Set these on the host. Never put them in the code.

| Setting | What it is |
| --- | --- |
| `APP_BASE_URL` | The store's address, such as `https://maitraautomobiles.in` |
| `APP_SECRET` | Random text of at least 32 characters |
| `ADMIN_EMAILS` | Admin emails, separated by commas |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | The database. For Neon, also set `DB_PARAMS=sslmode=require` |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | Google sign-in. The button is hidden until both are set. In Google's console, allow the redirect `<store address>/login/oauth2/code/google` |
| `RESEND_API_KEY`, `MAIL_FROM` | Sending email. The sender's domain must be verified in Resend |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | Razorpay. Start with test keys |
| `BUSINESS_PHONE`, `BUSINESS_EMAIL`, `BUSINESS_ADDRESS` | Shown in the footer and on the contact page |
| `SEED_SAMPLES` | `true` adds the 10 sample scooters to an empty store |
| `PAYMENTS_MODE=demo`, `MAIL_MODE=log` | Only for a test copy. Never set these on the live store |

In the Razorpay dashboard:

1. Turn on automatic capture. Without it, payments are returned to the customer.
2. Add a webhook to `<store address>/api/webhooks/razorpay` with the events `payment.captured` and `payment.failed`.

## Before opening the store

- Replace the sample scooters. Their names and specifications are made up.
- Fill in every yellow "To confirm" note on the policy pages, in `frontend/src/pages/Policies.tsx`.
- Make one small real booking and refund it.

## How bookings work

- Starting a booking takes the vehicle out of stock for 30 minutes, so two people cannot pay for the last one.
- A booking is confirmed only after Razorpay's signature is checked, from the browser or from the webhook.
- A payment that arrives after the vehicle was sold, or a second payment for one booking, is flagged on the dashboard.
- Refunds are made in Razorpay's dashboard. Cancelling a booking here only puts the vehicle back on sale.
