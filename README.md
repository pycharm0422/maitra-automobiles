# Maitra Automobiles store

An online store for electric scooters. Customers pay a booking deposit online or send an enquiry, and settle the balance
with the business directly. Admins manage scooters, bookings, enquiries and payments from a dashboard.

- `backend/`: Spring Boot 4.2 on Java 21, with PostgreSQL
- `frontend/`: React with TypeScript and Vite

In production the server also serves the React pages, so there is one thing to host.

## Try it on your computer

With [Docker Desktop](https://www.docker.com/products/docker-desktop/) installed:

```
docker compose up --build
```

Open http://localhost:8080. It has 10 sample scooters and a pretend payment screen, and no accounts are needed.
Login codes are not emailed in this mode. They appear in the terminal, in a line starting with `EMAIL to`.

To open the dashboard, log in as `admin@example.com`, then choose Admin.

If you ran an earlier version, it still has the sample cars. `docker compose down -v` erases that local database, with
everything in it, and the next start adds the scooters.

### While changing the code

You need Java 21, Maven, Node 22 and a PostgreSQL database named `maitra` (user and password also `maitra`).
`docker compose up db` starts one.

```
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=dev
cd frontend && npm install && npm run dev        # then open http://localhost:5173
```

Tests use a second, separate database that they empty each time:

```
docker compose exec db createdb -U maitra maitra_test
cd backend && mvn test
```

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
