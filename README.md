# Maitra Automobiles store

An online store for whole vehicles. Customers pay a booking deposit online or send an enquiry, and settle the balance
with the business directly. Admins manage vehicles, bookings, enquiries and payments from a dashboard.

- `backend/`: Spring Boot 4.2 on Java 21, with PostgreSQL
- `frontend/`: React with TypeScript and Vite

In production the server also serves the React pages, so there is one thing to host.

## Try it on your computer

With [Docker Desktop](https://www.docker.com/products/docker-desktop/) installed:

```
docker compose up --build
```

Open http://localhost:8080. It has 10 sample vehicles and a pretend payment screen, and no accounts are needed.
Login codes are not emailed in this mode. They appear in the terminal, in a line starting with `EMAIL to`.

To open the dashboard, log in as `admin@example.com`, then choose Admin.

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
| `SEED_SAMPLES` | `true` adds the 10 sample vehicles to an empty store |
| `PAYMENTS_MODE=demo`, `MAIL_MODE=log` | Only for a test copy. Never set these on the live store |

In the Razorpay dashboard:

1. Turn on automatic capture. Without it, payments are returned to the customer.
2. Add a webhook to `<store address>/api/webhooks/razorpay` with the events `payment.captured` and `payment.failed`.

## Before opening the store

- Replace the sample vehicles.
- Fill in every yellow "To confirm" note on the policy pages, in `frontend/src/pages/Policies.tsx`.
- Make one small real booking and refund it.

## How bookings work

- Starting a booking takes the vehicle out of stock for 30 minutes, so two people cannot pay for the last one.
- A booking is confirmed only after Razorpay's signature is checked, from the browser or from the webhook.
- A payment that arrives after the vehicle was sold, or a second payment for one booking, is flagged on the dashboard.
- Refunds are made in Razorpay's dashboard. Cancelling a booking here only puts the vehicle back on sale.
