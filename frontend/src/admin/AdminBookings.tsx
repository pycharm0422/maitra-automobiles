import { useState } from "react";
import { api, get, message, type BookingStatus, type Item } from "../api";
import { Plate, Problem, Status, Waiting } from "../components";
import { STATUSES, dateTime, dial, localPhone, rupees } from "../format";
import { useLoad } from "../store";
import { Table } from "./Table";

interface AdminBooking {
  number: string; status: BookingStatus; customerName: string; email: string | null; phone: string; atStore: boolean; address: string | null; city: string | null;
  state: string | null; pincode: string | null; items: Item[]; priceTotal: number; depositTotal: number; attention: string | null; createdAt: string;
}

/** The table of bookings. Loads them from /api/admin/bookings. */
export function AdminBookings() {
  const { data, error, setData } = useLoad(() => get<AdminBooking[]>("/admin/bookings"));
  const [paidOnly, setPaidOnly] = useState(true);
  const [problem, setProblem] = useState("");
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  const shown = data.filter((b) => !paidOnly || !["PENDING_PAYMENT", "EXPIRED"].includes(b.status));

  /** Waits for a change to one booking and puts the result in the table, or shows the error. */
  async function save(work: Promise<AdminBooking>) {
    setProblem("");
    try {
      const b = await work;
      setData((all) => all!.map((x) => (x.number === b.number ? b : x)));
    } catch (e) {
      setProblem(message(e));
    }
  }
  /** Changes the status of a booking through the API, after a question when it is a cancellation. Calls save. */
  function change(b: AdminBooking, status: string) {
    if (status === "CANCELLED" && !confirm(`Cancel ${b.number}? The vehicle goes back on sale. Refund the payment in Razorpay yourself.`)) return;
    save(api<AdminBooking>("PUT", `/admin/bookings/${b.number}/status`, { status }));
  }

  return <>
    <div className="toolbar">
      <label><input type="checkbox" checked={paidOnly} onChange={(e) => setPaidOnly(e.target.checked)} /> Paid bookings only</label>
      <a className="button quiet" href="/api/admin/bookings.csv" download>Download CSV</a>
    </div>
    <Problem>{problem}</Problem>
    <Table head={["Booking", "Customer", "Vehicles", "Online payment", "Balance", "Status"]} empty="No bookings yet.">
      {shown.map((b) => (
        <tr key={b.number}>
          <td><Plate>{b.number}</Plate><small>{dateTime(b.createdAt)}</small></td>
          <td>{b.customerName}<small><a href={dial(b.phone)}>{localPhone(b.phone)}</a></small>{b.email && <small>{b.email}</small>}<small>{b.atStore ? "Collects at the store" : `${b.address}, ${b.city}, ${b.state} ${b.pincode}`}</small></td>
          <td>{b.items.map((i) => <div key={i.vehicleId}>{i.vehicleName}</div>)}
            {b.attention && <p className="problem">{b.attention} <button className="link" onClick={() => save(api<AdminBooking>("DELETE", `/admin/bookings/${b.number}/attention`))}>Mark as handled</button></p>}</td>
          <td className="num">{rupees(b.depositTotal)}</td><td className="num">{rupees(b.priceTotal - b.depositTotal)}</td>
          <td>{["CONFIRMED", "READY", "DELIVERED"].includes(b.status)
            ? <select aria-label={`Status of ${b.number}`} value={b.status} onChange={(e) => change(b, e.target.value)}>
                {(["CONFIRMED", "READY", "DELIVERED", "CANCELLED"] as const).map((s) => <option key={s} value={s}>{STATUSES[s]}</option>)}
              </select>
            : <Status value={b.status} />}</td>
        </tr>
      ))}
    </Table>
  </>;
}
