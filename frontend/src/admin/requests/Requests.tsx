import { useState } from "react";
import { get } from "../../api";
import { Plate, Problem, Status, Waiting } from "../../components";
import { PAY_METHODS, dateTime, localPhone, rupees } from "../../format";
import { useLoad } from "../../store";
import { Table } from "../Table";
import { RequestForm } from "./RequestForm";
import { RequestPanel } from "./RequestPanel";
import type { PaymentRequest } from "./types";

/** Bookings that the admin makes for a customer, who then pays through a link, a QR code or this screen. */
export function Requests() {
  const { data, error, reload } = useLoad(() => get<PaymentRequest[]>("/admin/requests"));
  const [shown, setShown] = useState<{ request: PaymentRequest; isNew: boolean }>();
  if (shown) return <RequestPanel key={shown.request.number} start={shown.request} isNew={shown.isNew} close={() => { setShown(undefined); reload(); }} />;
  return <>
    <p>Book a vehicle for a customer and ask them to pay. Once they pay, the booking is recorded and they are registered as a customer.</p>
    <RequestForm created={(request) => setShown({ request, isNew: true })} />
    <h2>Earlier requests</h2>
    <Problem>{error}</Problem>
    {!data && !error && <Waiting />}
    {data && <Table head={["Booking", "Customer", "Vehicle", "Amount", "Payment type", "Status", ""]} empty="No payment requests yet.">
      {data.map((r) => <tr key={r.number}>
        <td><Plate>{r.number}</Plate><small>{dateTime(r.createdAt)}</small></td>
        <td>{r.customerName}<small>{localPhone(r.phone)}</small>{r.email && <small>{r.email}</small>}</td>
        <td>{r.vehicle}</td><td className="num">{rupees(r.amount)}</td><td>{PAY_METHODS[r.payMethod].name}</td><td><Status value={r.status} /></td>
        <td><button className="link" aria-label={`Open ${r.number}`} onClick={() => setShown({ request: r, isNew: false })}>Open</button></td>
      </tr>)}
    </Table>}
  </>;
}
