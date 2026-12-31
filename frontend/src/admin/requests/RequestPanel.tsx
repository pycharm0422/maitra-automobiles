import { useCallback, useEffect, useRef, useState } from "react";
import { api, get } from "../../api";
import { Plate, Problem, Status, Tick } from "../../components";
import { PAY_METHODS, dateTime, localPhone, rupees } from "../../format";
import { jumpTo } from "../../motion";
import { pay } from "../../payment";
import { useStore, useWork } from "../../store";
import { QrCode } from "./QrCode";
import { linkProblem, qrLink } from "./link";
import { isOpen, type PaymentRequest, type Via } from "./types";

const POLL = 4000;

/** Everything an admin can do with one request: show it, send it, take the payment here, or cancel it. */
export function RequestPanel({ start, isNew, close }: { start: PaymentRequest; isNew: boolean; close: () => void }) {
  const { loadVehicles } = useStore();
  const { busy, problem, run } = useWork();
  const [r, setR] = useState(start);
  const [sent, setSent] = useState("");
  const open = isOpen(r);
  const path = `/admin/requests/${r.number}`;

  /**
   * Sends the link that signs the customer in. The server makes a new code each time. For WhatsApp it answers with an
   * address to open, where the admin presses Send. The tab is opened first, because browsers block one that opens later.
   */
  const send = useCallback((via: Via) => {
    const tab = via === "WHATSAPP" ? window.open("", "_blank") : null;
    return run(async () => {
      setSent("");
      try {
        const { openToSend } = await api<{ openToSend: string | null }>("POST", `/admin/requests/${start.number}/send`, { via });
        if (openToSend && tab) { tab.opener = null; tab.location.replace(openToSend); }
        if (openToSend && !tab) throw new Error("Your browser blocked the WhatsApp tab. Allow pop-ups for this page and try again.");
        setSent(via === "EMAIL" ? `Emailed to ${start.email}. The link works for 10 minutes.` : "Press Send in WhatsApp. The link works for 10 minutes from now.");
      } catch (e) {
        tab?.close();
        throw e;
      }
    });
  }, [run, start]);

  // The email goes out by itself once, when the request has just been made.
  const emailed = useRef(false);
  useEffect(() => {
    if (isNew && start.email && !emailed.current) {
      emailed.current = true;
      send("EMAIL");
    }
  }, [isNew, start, send]);

  // The form or the list may have been scrolled down.
  useEffect(() => jumpTo(0), []);

  // The customer may pay on their own phone, so this page keeps asking.
  useEffect(() => {
    if (!open) return;
    const timer = setInterval(() => { if (!document.hidden) get<PaymentRequest>(path).then(setR, () => {}); }, POLL);
    return () => clearInterval(timer);
  }, [open, path]);

  /** Takes the payment on this screen. Calls pay with the address of the QR code, then reads the request again. */
  const payHere = () => run(async () => {
    const outcome = await pay(`/pay/${r.payToken}`);
    setR(await get<PaymentRequest>(path));
    if (!outcome.paid) throw new Error(outcome.reason);
  });
  /** Cancels the request through the API, after a question. Calls loadVehicles for the new stock. */
  const cancel = () => {
    if (!confirm(`Cancel the request for ${r.customerName}? The link stops working and the vehicle goes back on sale.`)) return;
    run(async () => { setR(await api<PaymentRequest>("DELETE", path)); loadVehicles(); });
  };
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
        <QrCode text={qrLink(r)} label={`QR code that opens the payment page for ${r.customerName}`} />
        <p>The customer scans this with their phone's camera and pays on their phone. They need no login, and are registered once they pay.</p>
        <button className="button wide" disabled={busy} onClick={payHere}>Take the payment on this screen</button>
      </section>
      <section>
        <h2>Send to the customer</h2>
        <p>The link signs the customer in and opens their booking. It works once, for 10 minutes, so send it again if they were too late.</p>
        <button className="button wide" disabled={busy} onClick={() => send("WHATSAPP")}>Send on WhatsApp</button>
        {r.email && <button className="button wide" disabled={busy} onClick={() => send("EMAIL")}>Send by email</button>}
        {sent && <p className="notice" role="status">{sent}</p>}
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
