import type { PaymentRequest } from "./types";

/** The address in the QR code. It opens the payment page without a login, and the payment registers the customer. */
export const qrLink = (r: PaymentRequest) => `${window.location.origin}/pay/${r.payToken}`;

/** Says why the customer's phone cannot open a link while the store is not online yet. Empty when it can. */
export function linkProblem(host = window.location.hostname) {
  if (["localhost", "127.0.0.1"].includes(host)) return "The store is running only on this computer, so a customer's phone cannot open the links or the QR code. You can still take the payment on this screen.";
  if (host.endsWith(".app.github.dev")) return "The store is running in a codespace. A customer's phone can open the links only if you set this port to Public in the Ports tab.";
  return "";
}
