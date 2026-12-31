import { useCallback, useEffect, useRef, useState } from "react";
import { api, get } from "../../api";
import { Plate, Problem, Status, Tick } from "../../components";
import { PAY_METHODS, dateTime, localPhone, rupees } from "../../format";
import { jumpTo } from "../../motion";
import { pay } from "../../payment";
import { useStore, useWork } from "../../store";
import { QrCode } from "./QrCode";
import { linkProblem, payLink, whatsApp } from "./link";
import { isOpen, type PaymentRequest } from "./types";

const POLL = 4000;

/** Everything an admin can do with one request: show it, send it, take the payment here, or cancel it. */
export function RequestPanel({ start, isNew, close }: { start: PaymentRequest; isNew: boolean; close: () => void }) {
  const { loadVehicles } = useStore();
  const { busy, problem, setProblem, run } = useWork();
  const [r, setR] = useState(start);
  const [mailed, setMailed] = useState("");
  const [copied, setCopied] = useState(false);
  const open = isOpen(r);
  const path = `/admin/requests/${r.number}`;

  const email = useCallback(() => run(async () => {
    setMailed("");
    await api("POST", `/admin/requests/${start.number}/email`);
    setMailed(`Sent to ${start.email}.`);
  }), [run, start]);

  // The email goes out by itself once, when the request has just been made.
  const sent = useRef(false);
  useEffect(() => {
    if (isNew && start.email && !sent.current) {
      sent.current = true;
      email();
    }
  }, [isNew, start, email]);

  // The form or the list may have been scrolled down.
  useEffect(() => jumpTo(0), []);

  // The customer may pay on their own phone, so this page keeps asking.
  useEffect(() => {
    if (!open) return;
    const timer = setInterval(() => { if (!document.hidden) get<PaymentRequest>(path).then(setR, () => {}); }, POLL);
    return () => clearInterval(timer);
  }, [open, path]);

  const payHere = () => run(async () => {
    const outcome = await pay(`/pay/${r.payToken}`);
    setR(await get<PaymentRequest>(path));
    if (!outcome.paid) throw new Error(outcome.reason);
  });
  const cancel = () => {
    if (!confirm(`Cancel the request for ${r.customerName}? The link stops working and the vehicle goes back on sale.`)) return;
    run(async () => { setR(await api<PaymentRequest>("DELETE", path)); loadVehicles(); });
  };
  const copy = () => navigator.clipboard.writeText(payLink(r)).then(() => setCopied(true), () => setProblem("The link could not be copied."));

  return <div className="request">
    <button className="link" onClick={close}>Back to payment requests</button>
    {r.paidAt && <div className="result result-good" role="status"><Tick /><div>
      <h2>{rupees(r.amount)} received</h2><p>{r.customerName} is registered as a customer, and the booking is recorded.</p>
    </div></div>}
    {open && <h2>{rupees(r.amount)} to pay by {r.customerName}</h2>}
    <div className="booking-head"><Plate large>{r.number}</Plate><Status value={r.status} /></div>
    {linkProblem() && open && <p className="small">{linkProblem()}</p>}
    <Problem>{problem}</Problem>
    {open && <div className="request-ways">
      <section>
        <h2>In the showroom</h2>
        <QrCode text={payLink(r)} label={`QR code that opens the payment page for ${r.customerName}`} />
        <p>The customer scans this with their phone's camera and pays on their phone.</p>
        <button className="button wide" disabled={busy} onClick={payHere}>Take the payment on this screen</button>
      </section>
      <section>
        <h2>Send to the customer</h2>
        <a className="button wide" href={whatsApp(r)} target="_blank" rel="noopener noreferrer">Send on WhatsApp</a>
        <p className="small">WhatsApp opens with the message ready. Press Send there.</p>
        {r.email && <><button className="button wide" disabled={busy} onClick={email}>{mailed ? "Send the email again" : "Send by email"}</button>
          {mailed && <p className="notice" role="status">{mailed}</p>}</>}
        <p><button className="link" onClick={copy}>{copied ? "Link copied" : "Copy the link"}</button></p>
      </section>
    </div>}
    <dl className="money">
      <div><dt>Customer</dt><dd>{r.customerName}, {localPhone(r.phone)}</dd></div>
      <div><dt>Vehicle</dt><dd>{r.vehicle}</dd></div>
      <div className="money-now"><dt>{r.paidAt ? "Paid" : "To pay now"}</dt><dd>{rupees(r.amount)}</dd></div>
      <div><dt>Balance, paid to us directly</dt><dd>{rupees(r.balance)}</dd></div>
      <div><dt>Payment type</dt><dd>{PAY_METHODS[r.payMethod].name}</dd></div>
      {r.status === "PENDING_PAYMENT" && r.holdExpiresAt && <div><dt>Vehicle kept until</dt><dd>{dateTime(r.holdExpiresAt)}</dd></div>}
    </dl>
    {open && <p><button className="link" disabled={busy} onClick={cancel}>Cancel this request</button></p>}
  </div>;
}
