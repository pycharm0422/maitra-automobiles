import { api, message, type Checkout } from "../api";
import { payInDemo } from "./demo";
import { payWithRazorpay } from "./razorpay";
import type { Outcome, PaymentWindow } from "./types";

export type { Outcome } from "./types";

/** One entry for each payment company the server can use. The pages do not need to know which it is. */
const WINDOWS: Record<Checkout["mode"], PaymentWindow> = { razorpay: payWithRazorpay, demo: payInDemo };

/** Starts a payment and waits for its result. The path is "/bookings/number", or "/pay/token" for a link that an admin sent. */
export async function pay(path: string): Promise<Outcome> {
  try {
    const checkout = await api<Checkout>("POST", `${path}/pay`);
    return await WINDOWS[checkout.mode]({ checkout, path });
  } catch (e) {
    return { paid: false, reason: message(e) };
  }
}
