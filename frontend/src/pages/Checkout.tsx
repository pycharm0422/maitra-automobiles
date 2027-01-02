import { useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate } from "react-router";
import { api, message, type Booking } from "../api";
import { Field, PhoneInput, Problem, useTitle } from "../components";
import { callable, fullName, inFull, rupees } from "../format";
import { useStore } from "../store";
import { PayPlanChoice, type PayPlan } from "../PayPlan";
import { Summary } from "./Cart";

/** The form for the customer's details before they pay. */
export function CheckoutPage() {
  useTitle("Book");
  const { me, cart, config } = useStore();
  const navigate = useNavigate();
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState("");
  const [atStore, setAtStore] = useState(false);
  const [plan, setPlan] = useState<PayPlan>("DEPOSIT");
  if (!cart.length) return <Navigate to="/cart" replace />;
  const price = cart.reduce((n, v) => n + v.price, 0);
  const deposit = cart.reduce((n, v) => n + v.deposit, 0);
  const full = plan === "FULL";

  /** Makes the booking through the API. Then opens its page, which starts the payment. */
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const typed = new FormData(e.currentTarget);
    typed.delete("plan");
    const contact = { ...Object.fromEntries(typed), atStore };
    setBusy(true);
    setProblem("");
    try {
      const b = await api<Booking>("POST", `/bookings?plan=${plan}`, contact);
      navigate(`/bookings/${b.number}`, { state: { pay: true } });
    } catch (err) {
      setProblem(message(err));
      setBusy(false);
    }
  }

  return (
    <form className="two" onSubmit={submit}>
      <div>
        <h1>Your details</h1>
        <p className="muted">We use these to call you about {full ? "" : "the balance and "}{atStore ? "when to collect it" : "delivery"}.
          {me && !me.email && <> To get the confirmation by email too, <Link to="/account">add your email</Link>.</>}</p>
        <Field label="Full name"><input name="name" autoComplete="name" defaultValue={me?.name} maxLength={120} required /></Field>
        <Field label="Mobile number"><PhoneInput placeholder="98765 43210" defaultValue={callable(me?.phone)} /></Field>
        <label className="check"><input type="checkbox" checked={atStore} onChange={(e) => setAtStore(e.target.checked)} />
          <span><strong>At store</strong><small>I will collect it at the store{config?.business.address && `, ${config.business.address}`}. No address needed.</small></span></label>
        {/* A disabled part of a form is neither checked nor sent, and keeps what was typed. */}
        <fieldset hidden={atStore} disabled={atStore}>
          <Field label="Address"><textarea name="address" autoComplete="street-address" rows={2} maxLength={500} required /></Field>
          <div className="row">
            <Field label="City"><input name="city" autoComplete="address-level2" maxLength={80} required /></Field>
            <Field label="State"><input name="state" autoComplete="address-level1" maxLength={80} required /></Field>
            <Field label="PIN code"><input name="pincode" inputMode="numeric" autoComplete="postal-code" pattern="[1-9][0-9]{5}" title="6 digits" maxLength={6} required /></Field>
          </div>
        </fieldset>
        {!inFull(price, deposit) && <PayPlanChoice price={price} deposit={deposit} plan={plan} choose={setPlan} />}
      </div>
      <Summary items={full ? cart.map((v) => ({ ...v, deposit: v.price })) : cart}>
        <ul className="plain">{cart.map((v) => <li key={v.id}>{fullName(v)}</li>)}</ul>
        <p className="small"><Link to="/cart">Change your cart</Link></p>
        <Problem>{problem}</Problem>
        <button className="button wide" disabled={busy}>{full ? `Pay ${rupees(price)} in full` : `Pay ${rupees(deposit)} deposit`}</button>
        <p className="muted small">We hold the vehicle for 30 minutes while you pay. See <Link to="/pages/refunds">cancellation and refunds</Link>.</p>
      </Summary>
    </form>
  );
}
