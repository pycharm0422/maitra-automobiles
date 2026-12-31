import type { Checkout } from "../api";

export type Outcome = { paid: true } | { paid: false; reason: string };

/** Lets the customer pay, tells the server, and answers once the result is known. The path is the booking's place in the API. */
export type PaymentWindow = (request: { checkout: Checkout; path: string }) => Promise<Outcome>;
