import { useState } from "react";
import { Link, useParams } from "react-router";
import { get, type BookingStatus, type Item, type PayMethod } from "../api";
import { Plate, Problem, Tick, Waiting, useTitle } from "../components";
import { PAY_METHODS, rupees } from "../format";
import { pay, type Outcome } from "../payment";
import { useLoad, useStore } from "../store";
import { Summary } from "./Cart";

interface PayView {
  number: string; status: BookingStatus; items: Item[]; priceTotal: number; depositTotal: number; customerName: string; payMethod: PayMethod; paidAt: string | null;
}

/** The page behind the QR code that an admin shows in the showroom. It needs no login, and the payment registers the customer. */
export function PayPage() {
  const { token = "" } = useParams();
  const { config } = useStore();
  const { data: b, error, setData } = useLoad(() => get<PayView>(`/pay/${token}`), token);
  const [outcome, setOutcome] = useState<Outcome>();
  const [busy, setBusy] = useState(false);
  useTitle("Pay for your booking");
  if (error) return <section className="narrow"><h1>Payment page not found</h1><p>Scan the QR code again, or ask the store for a new one.</p><Problem>{error}</Problem></section>;
  if (!b) return <Waiting />;
  if (b.status === "CANCELLED") return <section className="narrow"><h1>This booking is closed</h1><p>The booking {b.number} was cancelled. Ask the store for a new link if you still want the vehicle.</p><Link className="button" to="/">See all vehicles</Link></section>;

  /** Takes the payment and shows what came of it. Calls pay, then reads the booking again. */
  async function start() {
    setBusy(true);
    setOutcome(undefined);
    setOutcome(await pay(`/pay/${token}`));
    setData(await get<PayView>(`/pay/${token}`).catch(() => b));
    setBusy(false);
  }

  return (
    <section className="two">
      <div>
        {b.paidAt ? <div className="result result-good" role="status"><Tick /><div>
          <h1>Booking confirmed</h1><p>We received your {rupees(b.depositTotal)}. To see this booking later, log in with the mobile number or email you gave us.</p>
        </div></div> : <h1>Hello {b.customerName}, pay to book your vehicle</h1>}
        {!b.paidAt && outcome && !outcome.paid && <div className="result result-bad" role="alert"><h2>Payment not completed</h2><p>{outcome.reason}</p></div>}
        <div className="booking-head"><Plate large>{b.number}</Plate></div>
        <ul className="lines">{b.items.map((i) => <li key={i.vehicleId}><div><strong>{i.vehicleName}</strong><p className="muted">Full price {rupees(i.price)}</p></div></li>)}</ul>
        <p>You collect the vehicle at the store.{config?.business.address && <><br />{config.business.address}</>}</p>
      </div>
      <Summary items={b.items} paid={!!b.paidAt}>
        {!b.paidAt && <button className="button wide" disabled={busy} onClick={start}>{busy ? "Waiting for payment…" : `Pay ${rupees(b.depositTotal)}${PAY_METHODS[b.payMethod].by}`}</button>}
      </Summary>
    </section>
  );
}
