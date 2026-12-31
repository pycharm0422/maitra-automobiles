import { get } from "../api";
import { Problem, Waiting } from "../components";
import { dateTime, rupees } from "../format";
import { useLoad } from "../store";
import { Table } from "./Table";

/** Every payment, including the failed ones. Loads them from /api/admin/payments. */
export function Payments() {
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
