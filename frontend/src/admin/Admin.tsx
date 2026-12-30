import { useState } from "react";
import { NavLink, useParams } from "react-router";
import { api, get, message, type BookingStatus, type Item } from "../api";
import { Plate, Problem, Status, Waiting, useTitle } from "../components";
import { STATUSES, dateTime, rupees } from "../format";
import { useLoad } from "../store";
import { AdminVehicles } from "./AdminVehicles";

const SECTIONS: Record<string, [string, () => React.ReactNode]> = {
  overview: ["Overview", Overview], vehicles: ["Vehicles", AdminVehicles], bookings: ["Bookings", AdminBookings],
  enquiries: ["Enquiries", Enquiries], carts: ["Carts", Carts], payments: ["Payments", Payments], customers: ["Customers", Customers],
};

export default function Admin() {
  const { section = "overview" } = useParams();
  const [title, Section] = SECTIONS[section] ?? SECTIONS.overview;
  useTitle(`${title}, admin`);
  return (
    <div className="admin">
      <nav aria-label="Admin">
        {Object.entries(SECTIONS).map(([key, [name]]) => <NavLink key={key} to={key === "overview" ? "/admin" : `/admin/${key}`} end>{name}</NavLink>)}
      </nav>
      <section><h1>{title}</h1><Section /></section>
    </div>
  );
}

interface OverviewData {
  depositsToday: number; depositsMonth: number; openBookings: number; needAttention: number; newEnquiries: number;
  peopleWithCarts: number; failedPaymentsMonth: number;
  topVehicles: { vehicleName: string; bookings: number }[]; lowStock: { id: number; vehicleName: string; stock: number }[];
}

function Overview() {
  const { data: d, error } = useLoad(() => get<OverviewData>("/admin/overview"));
  if (error) return <Problem>{error}</Problem>;
  if (!d) return <Waiting />;
  return <>
    {d.needAttention > 0 && <p className="problem"><NavLink to="/admin/bookings">{d.needAttention} {d.needAttention === 1 ? "booking needs" : "bookings need"} your attention</NavLink></p>}
    <dl className="figures">
      <div><dt>Deposits today</dt><dd>{rupees(d.depositsToday)}</dd></div>
      <div><dt>Deposits this month</dt><dd>{rupees(d.depositsMonth)}</dd></div>
      <div><dt>Open bookings</dt><dd>{d.openBookings}</dd></div>
      <div><dt>New enquiries</dt><dd>{d.newEnquiries}</dd></div>
      <div><dt>People with items in cart</dt><dd>{d.peopleWithCarts}</dd></div>
      <div><dt>Failed payments this month</dt><dd>{d.failedPaymentsMonth}</dd></div>
    </dl>
    <div className="pair">
      <div><h2>Most booked</h2>{d.topVehicles.length ? <ol>{d.topVehicles.map((v) => <li key={v.vehicleName}>{v.vehicleName} <span className="muted">({v.bookings})</span></li>)}</ol> : <p className="muted">No bookings yet.</p>}</div>
      <div><h2>Low stock</h2>{d.lowStock.length ? <ul>{d.lowStock.map((v) => <li key={v.id}>{v.vehicleName} <span className="muted">({v.stock ? `${v.stock} left` : "none left"})</span></li>)}</ul> : <p className="muted">Every vehicle has 2 or more.</p>}</div>
    </div>
  </>;
}

interface AdminBooking {
  number: string; status: BookingStatus; customerName: string; email: string; phone: string; address: string; city: string;
  state: string; pincode: string; items: Item[]; priceTotal: number; depositTotal: number; attention: string | null; createdAt: string;
}

function AdminBookings() {
  const { data, error, setData } = useLoad(() => get<AdminBooking[]>("/admin/bookings"));
  const [paidOnly, setPaidOnly] = useState(true);
  const [problem, setProblem] = useState("");
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  const shown = data.filter((b) => !paidOnly || !["PENDING_PAYMENT", "EXPIRED"].includes(b.status));

  async function save(work: Promise<AdminBooking>) {
    setProblem("");
    try {
      const b = await work;
      setData((all) => all!.map((x) => (x.number === b.number ? b : x)));
    } catch (e) {
      setProblem(message(e));
    }
  }
  function change(b: AdminBooking, status: string) {
    if (status === "CANCELLED" && !confirm(`Cancel ${b.number}? The vehicle goes back on sale. Refund the deposit in Razorpay yourself.`)) return;
    save(api<AdminBooking>("PUT", `/admin/bookings/${b.number}/status`, { status }));
  }

  return <>
    <div className="toolbar">
      <label><input type="checkbox" checked={paidOnly} onChange={(e) => setPaidOnly(e.target.checked)} /> Paid bookings only</label>
      <a className="button quiet" href="/api/admin/bookings.csv" download>Download CSV</a>
    </div>
    <Problem>{problem}</Problem>
    <Table head={["Booking", "Customer", "Vehicles", "Deposit", "Balance", "Status"]} empty="No bookings yet.">
      {shown.map((b) => (
        <tr key={b.number}>
          <td><Plate>{b.number}</Plate><small>{dateTime(b.createdAt)}</small></td>
          <td>{b.customerName}<small><a href={`tel:${b.phone}`}>{b.phone}</a></small><small>{b.email}</small><small>{b.address}, {b.city}, {b.state} {b.pincode}</small></td>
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

interface EnquiryRow { id: number; vehicleName: string | null; name: string; phone: string; email: string | null; message: string; status: string; createdAt: string }

function Enquiries() {
  const { data, error, setData } = useLoad(() => get<EnquiryRow[]>("/admin/enquiries"));
  const [problem, setProblem] = useState("");
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  async function change(id: number, status: string) {
    setProblem("");
    try {
      await api("PUT", `/admin/enquiries/${id}/status`, { status });
      setData((all) => all!.map((x) => (x.id === id ? { ...x, status } : x)));
    } catch (e) {
      setProblem(message(e));
    }
  }
  return <>
    <Problem>{problem}</Problem>
    <Table head={["Received", "Customer", "Vehicle", "Question", "Status"]} empty="No enquiries yet.">
      {data.map((e) => (
        <tr key={e.id}>
          <td>{dateTime(e.createdAt)}</td>
          <td>{e.name}<small><a href={`tel:${e.phone}`}>{e.phone}</a></small>{e.email && <small>{e.email}</small>}</td>
          <td>{e.vehicleName}</td><td className="wrap">{e.message}</td>
          <td><select aria-label={`Status of enquiry from ${e.name}`} value={e.status} onChange={(x) => change(e.id, x.target.value)}>
            <option value="NEW">New</option><option value="CONTACTED">Contacted</option><option value="CLOSED">Closed</option>
          </select></td>
        </tr>
      ))}
    </Table>
  </>;
}

function Carts() {
  const { data, error } = useLoad(() => get<{ vehicleId: number; vehicleName: string; stock: number; people: number; lastAdded: string | null }[]>("/admin/carts"));
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  return <Table head={["Vehicle", "People with it in cart", "In stock", "Last added"]} empty="No vehicles yet.">
    {data.map((c) => <tr key={c.vehicleId}><td>{c.vehicleName}</td><td className="num"><strong>{c.people}</strong></td><td className="num">{c.stock}</td><td>{c.lastAdded ? dateTime(c.lastAdded) : ""}</td></tr>)}
  </Table>;
}

function Payments() {
  const { data, error } = useLoad(() => get<{ paymentId: string; bookingNumber: string; customerName: string; status: string; amount: number; method: string | null; error: string | null; createdAt: string }[]>("/admin/payments"));
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  return <Table head={["Time", "Booking", "Customer", "Amount", "Result", "Payment reference"]} empty="No payments yet.">
    {data.map((p) => <tr key={p.paymentId + p.status}>
      <td>{dateTime(p.createdAt)}</td><td>{p.bookingNumber}</td><td>{p.customerName}</td><td className="num">{rupees(p.amount)}</td>
      <td><span className={`status status-${p.status === "SUCCESS" ? "confirmed" : "cancelled"}`}>{p.status === "SUCCESS" ? "Successful" : "Failed"}</span>{p.error && <small>{p.error}</small>}</td>
      <td>{p.paymentId}{p.method && <small>{p.method}</small>}</td>
    </tr>)}
  </Table>;
}

function Customers() {
  const { data, error } = useLoad(() => get<{ email: string; name: string | null; role: string; bookings: number; depositsPaid: number; createdAt: string; lastLoginAt: string }[]>("/admin/customers"));
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  return <Table head={["Customer", "Paid bookings", "Deposits paid", "Joined", "Last login"]} empty="No customers yet.">
    {data.map((c) => <tr key={c.email}><td>{c.name ?? c.email}{c.name && <small>{c.email}</small>}{c.role === "ADMIN" && <small>Admin</small>}</td>
      <td className="num">{c.bookings}</td><td className="num">{rupees(c.depositsPaid)}</td><td>{dateTime(c.createdAt)}</td><td>{dateTime(c.lastLoginAt)}</td></tr>)}
  </Table>;
}

export function Table({ head, empty, children }: { head: string[]; empty: string; children: React.ReactNode[] }) {
  if (!children.length) return <p className="empty">{empty}</p>;
  return <div className="table" tabIndex={0} role="region" aria-label="Table"><table><thead><tr>{head.map((h, i) => <th key={i} scope="col">{h}</th>)}</tr></thead><tbody>{children}</tbody></table></div>;
}
