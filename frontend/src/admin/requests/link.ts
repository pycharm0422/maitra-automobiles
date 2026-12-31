import { localPhone, rupees } from "../../format";
import type { PaymentRequest } from "./types";

export const payLink = (r: PaymentRequest) => `${window.location.origin}/pay/${r.payToken}`;

/** Opens WhatsApp with the customer's chat and the message ready. The admin presses Send there. */
export function whatsApp(r: PaymentRequest) {
  const text = `Hello ${r.customerName}, please pay ${rupees(r.amount)} to book your ${r.vehicle} at Maitra Automobiles. Pay here: ${payLink(r)}\nWe keep the vehicle for you for 24 hours.`;
  return `https://wa.me/91${localPhone(r.phone)}?text=${encodeURIComponent(text)}`;
}

/** Why the customer's phone cannot open the link, while the store is not online yet. */
export function linkProblem(host = window.location.hostname) {
  if (["localhost", "127.0.0.1"].includes(host)) return "The store is running only on this computer, so a customer's phone cannot open the link or the QR code. You can still take the payment on this screen.";
  if (host.endsWith(".app.github.dev")) return "The store is running in a codespace. A customer's phone can open the link only if you set this port to Public in the Ports tab.";
  return "";
}
