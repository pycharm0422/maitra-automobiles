import { rupees } from "./format";

/** The deposit that the admin has set, or the whole price. */
export type PayPlan = "DEPOSIT" | "FULL";
/** UPI takes no more than this in one payment. Razorpay lists it under "Transaction limits". */
const UPI_LIMIT = 100000;

/** Lets the customer choose between the deposit and full payment. It tells its owner when the choice changes. */
export function PayPlanChoice({ price, deposit, plan, choose }: { price: number; deposit: number; plan: PayPlan; choose: (plan: PayPlan) => void }) {
  return (
    <fieldset className="plans">
      <legend>How much do you want to pay now?</legend>
      <label className="check"><input type="radio" name="plan" checked={plan === "DEPOSIT"} onChange={() => choose("DEPOSIT")} />
        <span><strong>Deposit, {rupees(deposit)}</strong><small>You pay the balance of {rupees(price - deposit)} to us directly.</small></span></label>
      <label className="check"><input type="radio" name="plan" checked={plan === "FULL"} onChange={() => choose("FULL")} />
        <span><strong>Full payment, {rupees(price)}</strong><small>Nothing is left to pay at the store.
          {price > UPI_LIMIT && <> UPI takes up to {rupees(UPI_LIMIT)} at a time, so use a card or net banking.</>}</small></span></label>
    </fieldset>
  );
}
