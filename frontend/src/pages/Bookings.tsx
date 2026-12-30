import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router";
import { api, get, message, type Booking, type Checkout } from "../api";
import { Plate, Problem, Status, Waiting, useTitle } from "../components";
import { date, rupees } from "../format";
import { payWithRazorpay, type Outcome } from "../payment";
import { useLoad, useStore } from "../store";
import { Summary } from "./Cart";

export function Bookings() {
  useTitle("My bookings");
  const { data, error } = useLoad(() => get<Booking[]>("/bookings"));
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  if (!data.length) return <section className="narrow"><h1>No bookings yet</h1><p>Your bookings and their status will show here.</p><Link className="button" to="/">See all vehicles</Link></section>;
  return (
    <section>
      <h1>My bookings</h1>
      <ul className="lines bookings">
        {data.map((b) => (
          <li key={b.number}>
            <Link to={`/bookings/${b.number}`}><Plate>{b.number}</Plate></Link>
            <div><strong>{b.items.map((i) => i.vehicleName).join(", ")}</strong><p className="muted">{date(b.createdAt)}, deposit {rupees(b.depositTotal)}</p></div>
            <Status value={b.status} />
          </li>
        ))}
      </ul>
    </section>
  );
}

export function BookingPage() {
  const { number = "" } = useParams();
  const { me, refresh } = useStore();
  const { data: b, error, setData } = useLoad(() => get<Booking>(`/bookings/${number}`), number);
  const [outcome, setOutcome] = useState<Outcome>();
  const [busy, setBusy] = useState(false);
  const [demo, setDemo] = useState<(success: boolean) => void>();
  const location = useLocation();
  const navigate = useNavigate();
  const started = useRef(false);
  useTitle(`Booking ${number}`);

  const pay = useCallback(async (booking: Booking) => {
    setBusy(true);
    setOutcome(undefined);
    try {
      const checkout = await api<Checkout>("POST", `/bookings/${booking.number}/pay`);
      if (checkout.mode === "demo") {
        const success = await new Promise<boolean>((resolve) => setDemo(() => resolve));
        setDemo(undefined);
        await api("POST", `/bookings/${booking.number}/demo-payment`, { success });
        setOutcome(success ? { paid: true } : { paid: false, reason: "The bank declined the payment (demo)." });
      } else {
        setOutcome(await payWithRazorpay(checkout, booking, me?.email ?? ""));
      }
    } catch (e) {
      setOutcome({ paid: false, reason: message(e) });
    }
    setData(await get<Booking>(`/bookings/${booking.number}`).catch(() => booking));
    refresh();
    setBusy(false);
  }, [me, refresh, setData]);

  // Checkout sends the customer here to pay straight away. Clearing the flag stops a page refresh from paying again.
  useEffect(() => {
    if (b && location.state?.pay && !started.current) {
      started.current = true;
      navigate(location.pathname, { replace: true, state: null });
      pay(b);
    }
  }, [b, location, navigate, pay]);

  if (error) return <section className="narrow"><h1>Booking not found</h1><Problem>{error}</Problem><Link className="button" to="/bookings">My bookings</Link></section>;
  if (!b) return <Waiting />;
  const unpaid = !b.paidAt;

  return (
    <section className="two">
      <div>
        {b.paidAt && outcome?.paid && <div className="result result-good" role="status">
          <h1>Booking confirmed</h1>
          <p>We received your deposit of {rupees(b.depositTotal)} and emailed the details to {me?.email}. We will call you on {b.phone} about the balance and delivery.</p>
        </div>}
        {unpaid && outcome && !outcome.paid && <div className="result result-bad" role="alert">
          <h1>Payment not completed</h1><p>{outcome.reason}</p>
          <p>Your vehicle is still in your cart. You can try again.</p>
        </div>}
        <div className="booking-head"><Plate large>{b.number}</Plate><Status value={b.status} /></div>
        <ul className="lines">
          {b.items.map((i) => <li key={i.vehicleId}><div><strong>{i.vehicleName}</strong><p className="muted">Full price {rupees(i.price)}</p></div><strong>{rupees(i.deposit)}</strong></li>)}
        </ul>
        <h2>Your details</h2>
        <p>{b.customerName}, {b.phone}<br />{b.address}<br />{b.city}, {b.state} {b.pincode}</p>
      </div>
      <Summary items={b.items} paid={!unpaid}>
        {unpaid ? <button className="button wide" disabled={busy} onClick={() => pay(b)}>{busy ? "Waiting for payment…" : outcome ? "Try payment again" : `Pay ${rupees(b.depositTotal)} deposit`}</button>
          : <p className="muted">Paid on {date(b.paidAt!)}.</p>}
      </Summary>
      {demo && <DemoPayment amount={b.depositTotal} choose={demo} />}
    </section>
  );
}

function DemoPayment({ amount, choose }: { amount: number; choose: (success: boolean) => void }) {
  const ref = useRef<HTMLDialogElement>(null);
  useEffect(() => ref.current?.showModal(), []);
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
