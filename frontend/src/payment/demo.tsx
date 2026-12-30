import { useEffect, useRef } from "react";
import { createRoot } from "react-dom/client";
import { api } from "../api";
import { rupees } from "../format";
import type { PaymentWindow } from "./types";

/** A pretend payment screen that stands in for Razorpay until the account is connected. */
export const payInDemo: PaymentWindow = async ({ booking }) => {
  const success = await ask(booking.depositTotal);
  await api("POST", `/bookings/${booking.number}/demo-payment`, { success });
  return success ? { paid: true } : { paid: false, reason: "The bank declined the payment (demo)." };
};

function ask(amount: number) {
  const host = document.body.appendChild(document.createElement("div"));
  const root = createRoot(host);
  return new Promise<boolean>((resolve) => root.render(<DemoDialog amount={amount} choose={resolve} />))
    .finally(() => { root.unmount(); host.remove(); });
}

function DemoDialog({ amount, choose }: { amount: number; choose: (success: boolean) => void }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => { ref.current?.showModal(); }, []);
  return (
    <dialog ref={ref} onCancel={(e) => { e.preventDefault(); choose(false); }}>
      <h2>Test payment</h2>
      <p>This stands in for Razorpay until your account is connected. No money moves.</p>
      <p className="card-price">{rupees(amount)}</p>
      <button className="button wide" onClick={() => choose(true)}>Pay successfully</button>
      <button className="button quiet wide" onClick={() => choose(false)}>Make the payment fail</button>
    </dialog>
  );
}
