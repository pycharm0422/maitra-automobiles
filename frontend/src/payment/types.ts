import type { Booking, Checkout } from "../api";

export type Outcome = { paid: true } | { paid: false; reason: string };

/** Lets the customer pay, tells the server, and answers once the result is known. */
export type PaymentWindow = (request: { checkout: Checkout; booking: Booking; email: string }) => Promise<Outcome>;
