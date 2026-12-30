import type { Checkout } from "../api";
import { payInDemo } from "./demo";
import { payWithRazorpay } from "./razorpay";
import type { PaymentWindow } from "./types";

export type { Outcome } from "./types";

/** One entry for each payment company the server can use. The booking page does not need to know which it is. */
const WINDOWS: Record<Checkout["mode"], PaymentWindow> = { razorpay: payWithRazorpay, demo: payInDemo };

export const openPaymentWindow: PaymentWindow = (request) => WINDOWS[request.checkout.mode](request);
