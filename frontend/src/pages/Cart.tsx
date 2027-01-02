import { useState } from "react";
import { Link } from "react-router";
import { api, message, type Vehicle } from "../api";
import { Problem, VehiclePicture, useTitle } from "../components";
import { fullName, inFull, rupees } from "../format";
import { useStore } from "../store";

/** The page with the vehicles that the customer wants to book. */
export function Cart() {
  useTitle("Cart");
  const { cart, setCart } = useStore();
  const [problem, setProblem] = useState("");
  const soldOut = cart.some((v) => v.stock < 1);

  /** Takes a vehicle out of the cart through the API. */
  async function remove(v: Vehicle) {
    setProblem("");
    try {
      setCart(await api<Vehicle[]>("DELETE", `/cart/${v.id}`));
    } catch (e) {
      setProblem(message(e));
    }
  }

  if (!cart.length) return <section className="narrow"><h1>Your cart is empty</h1><p>Choose Buy now on a scooter or bike to book it with a deposit.</p><Link className="button" to="/">See all vehicles</Link></section>;
  return (
    <section className="two">
      <div>
        <h1>Your cart</h1>
        <ul className="lines">
          {cart.map((v) => (
            <li key={v.id}>
              <VehiclePicture vehicle={v} />
              <div>
                <Link to={`/vehicles/${v.id}`}><strong>{fullName(v)}</strong></Link>
                <p className="muted">Full price {rupees(v.price)}</p>
                {v.stock < 1 && <p className="sold">Not available right now. Someone may be paying for it.</p>}
                <button className="link" onClick={() => remove(v)} aria-label={`Remove ${fullName(v)}`}>Remove</button>
              </div>
              <strong>{rupees(v.deposit)}</strong>
            </li>
          ))}
        </ul>
        <Problem>{problem}</Problem>
      </div>
      <Summary items={cart}>
        {soldOut ? <p className="sold">Remove the unavailable vehicle to continue.</p> : <Link className="button wide" to="/checkout">Continue to booking</Link>}
        {!soldOut && <p className="muted small">In the next step you choose between the deposit and full payment.</p>}
      </Summary>
    </section>
  );
}

/** The box with the full price, the amount to pay now and the balance. The deposit of an item is what is paid online for it. Calls inFull. */
export function Summary({ items, paid, children }: { items: { price: number; deposit: number }[]; paid?: boolean; children?: React.ReactNode }) {
  const price = items.reduce((n, v) => n + v.price, 0);
  const deposit = items.reduce((n, v) => n + v.deposit, 0);
  const full = inFull(price, deposit);
  return (
    <aside className="summary">
      <dl className="money">
        <div><dt>Full price</dt><dd>{rupees(price)}</dd></div>
        <div className="money-now"><dt>{paid ? (full ? "Paid in full" : "Deposit paid") : full ? "Pay now, in full" : "Pay now to book"}</dt><dd>{rupees(deposit)}</dd></div>
        <div><dt>Balance, paid to us directly</dt><dd>{rupees(price - deposit)}</dd></div>
      </dl>
      {children}
    </aside>
  );
}
