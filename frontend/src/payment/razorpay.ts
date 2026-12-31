import { api, get, message, type PayMethod } from "../api";
import type { PaymentWindow } from "./types";

interface RazorpayFailure { error: { code: string; description: string; metadata?: { payment_id?: string } } }
interface RazorpayWindow { open(): void; on(event: "payment.failed", handler: (r: RazorpayFailure) => void): void }
declare global {
  interface Window { Razorpay?: new (options: object) => RazorpayWindow }
}

/** Loads Razorpay's own script, once, when somebody first pays. */
function loadRazorpay() {
  return new Promise<void>((resolve, reject) => {
    if (window.Razorpay) return resolve();
    const script = document.createElement("script");
    script.src = "https://checkout.razorpay.com/v1/checkout.js";
    script.onload = () => resolve();
    script.onerror = () => { script.remove(); reject(new Error("The payment window did not load. Check your connection and try again.")); };
    document.head.append(script);
  });
}

/** Razorpay's own names for the ways to pay. */
const METHODS: Record<Exclude<PayMethod, "ANY">, { title: string; methods: string[] }> = {
  UPI: { title: "Pay by UPI", methods: ["upi"] }, CARD: { title: "Pay by card", methods: ["card"] },
  OTHER: { title: "Net banking and wallets", methods: ["netbanking", "wallet"] },
};

/** Makes the window offer only what the customer chose. */
function only(chosen: PayMethod) {
  if (chosen === "ANY") return {};
  const { title, methods } = METHODS[chosen];
  return { config: { display: {
    blocks: { chosen: { name: title, instruments: methods.map((method) => ({ method })) } },
    sequence: ["block.chosen"], preferences: { show_default_blocks: false },
  } } };
}

/** Opens Razorpay's window and resolves once the payment is confirmed, has failed, or the window is closed. */
export const payWithRazorpay: PaymentWindow = async ({ checkout, path }) => {
  await loadRazorpay();
  return new Promise((resolve) => {
    let reason = "You closed the payment window before paying.";
    const razorpay = new window.Razorpay!({
      key: checkout.keyId, order_id: checkout.orderId, amount: checkout.amount, currency: "INR",
      name: "Maitra Automobiles", description: `Booking ${checkout.bookingNumber}`,
      prefill: { name: checkout.customerName, email: checkout.email ?? "", contact: checkout.phone },
      ...only(checkout.payMethod),
      theme: { color: "#14213d" },
      handler: async (r: { razorpay_payment_id: string; razorpay_signature: string }) => {
        try {
          await api("POST", `${path}/payment`, { paymentId: r.razorpay_payment_id, signature: r.razorpay_signature });
          resolve({ paid: true });
        } catch (e) {
          // Razorpay also tells the server directly, so wait a little before calling it a failure.
          resolve((await confirmedSoon(path)) ? { paid: true }
            : { paid: false, reason: `${message(e)} If money was taken, do not pay again. This page will update once Razorpay confirms it.` });
        }
      },
      modal: { ondismiss: () => resolve({ paid: false, reason }) },
    });
    // The customer can still try again inside Razorpay's window, so this only records the failure.
    razorpay.on("payment.failed", ({ error }) => {
      reason = error.description || "The payment failed.";
      if (error.metadata?.payment_id) {
        api("POST", `${path}/payment-failed`, { paymentId: error.metadata.payment_id, reason }).catch(() => {});
      }
    });
    razorpay.open();
  });
};

/** Asks the server up to five times whether the payment has arrived by another way. */
async function confirmedSoon(path: string) {
  for (let i = 0; i < 5; i++) {
    await new Promise((r) => setTimeout(r, 2000));
    const b = await get<{ paidAt: string | null }>(path).catch(() => null);
    if (b?.paidAt) return true;
  }
  return false;
}
