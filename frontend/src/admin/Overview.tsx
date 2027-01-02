import { NavLink } from "react-router";
import { get } from "../api";
import { Problem, Waiting } from "../components";
import { rupees } from "../format";
import { useLoad } from "../store";

interface OverviewData {
  totals: {
    depositsToday: number; depositsMonth: number; openBookings: number; needAttention: number; newEnquiries: number;
    peopleWithCarts: number; failedPaymentsMonth: number;
  };
  topVehicles: { vehicleName: string; bookings: number }[]; lowStock: { id: number; vehicleName: string; stock: number }[];
}

/** The first page of the dashboard, with its numbers. Loads them from /api/admin/overview. */
export function Overview() {
  const { data: d, error } = useLoad(() => get<OverviewData>("/admin/overview"));
  if (error) return <Problem>{error}</Problem>;
  if (!d) return <Waiting />;
  return <>
    {d.totals.needAttention > 0 && <p className="problem"><NavLink to="/admin/bookings">{d.totals.needAttention} {d.totals.needAttention === 1 ? "booking needs" : "bookings need"} your attention</NavLink></p>}
    <dl className="figures">
      <div><dt>Paid online today</dt><dd>{rupees(d.totals.depositsToday)}</dd></div>
      <div><dt>Paid online this month</dt><dd>{rupees(d.totals.depositsMonth)}</dd></div>
      <div><dt>Open bookings</dt><dd>{d.totals.openBookings}</dd></div>
      <div><dt>New enquiries</dt><dd>{d.totals.newEnquiries}</dd></div>
      <div><dt>People with items in cart</dt><dd>{d.totals.peopleWithCarts}</dd></div>
      <div><dt>Failed payments this month</dt><dd>{d.totals.failedPaymentsMonth}</dd></div>
    </dl>
    <div className="pair">
      <div><h2>Most booked</h2>{d.topVehicles.length ? <ol>{d.topVehicles.map((v) => <li key={v.vehicleName}>{v.vehicleName} <span className="muted">({v.bookings})</span></li>)}</ol> : <p className="muted">No bookings yet.</p>}</div>
      <div><h2>Low stock</h2>{d.lowStock.length ? <ul>{d.lowStock.map((v) => <li key={v.id}>{v.vehicleName} <span className="muted">({v.stock ? `${v.stock} left` : "none left"})</span></li>)}</ul> : <p className="muted">Every vehicle has 2 or more.</p>}</div>
    </div>
  </>;
}
