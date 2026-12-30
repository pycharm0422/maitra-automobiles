import { api, get, message, type Booking, type Checkout } from "./api";

export type Outcome = { paid: true } | { paid: false; reason: string };

interface RazorpayFailure { error: { code: string; description: string; metadata?: { payment_id?: string } } }
interface RazorpayWindow { open(): void; on(event: "payment.failed", handler: (r: RazorpayFailure) => void): void }
declare global {
  interface Window { Razorpay?: new (options: object) => RazorpayWindow }
}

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

/** Opens Razorpay's window and resolves once the payment is confirmed, has failed, or the window is closed. */
export async function payWithRazorpay(checkout: Checkout, booking: Booking, email: string): Promise<Outcome> {
  await loadRazorpay();
  return new Promise((resolve) => {
    let reason = "You closed the payment window before paying.";
    const razorpay = new window.Razorpay!({
      key: checkout.keyId, order_id: checkout.orderId, amount: checkout.amount, currency: "INR",
      name: "Maitra Automobiles", description: `Booking deposit ${booking.number}`,
      prefill: { name: booking.customerName, email, contact: booking.phone },
      theme: { color: "#14213d" },
      handler: async (r: { razorpay_payment_id: string; razorpay_signature: string }) => {
        try {
          await api("POST", `/bookings/${booking.number}/payment`, { paymentId: r.razorpay_payment_id, signature: r.razorpay_signature });
          resolve({ paid: true });
        } catch (e) {
          // Razorpay also tells the server directly, so wait a little before calling it a failure.
          resolve((await confirmedSoon(booking.number)) ? { paid: true }
            : { paid: false, reason: `${message(e)} If money was taken, do not pay again. This page will update once Razorpay confirms it.` });
        }
      },
      modal: { ondismiss: () => resolve({ paid: false, reason }) },
    });
    // The customer can still try again inside Razorpay's window, so this only records the failure.
    razorpay.on("payment.failed", ({ error }) => {
      reason = error.description || "The payment failed.";
      if (error.metadata?.payment_id) {
        api("POST", `/bookings/${booking.number}/payment-failed`, { paymentId: error.metadata.payment_id, reason }).catch(() => {});
      }
    });
    razorpay.open();
  });
}

async function confirmedSoon(number: string) {
  for (let i = 0; i < 5; i++) {
    await new Promise((r) => setTimeout(r, 2000));
    const b = await get<Booking>(`/bookings/${number}`).catch(() => null);
    if (b?.paidAt) return true;
  }
  return false;
}
