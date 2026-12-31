import { get } from "../api";
import { Problem, Waiting } from "../components";
import { dateTime, localPhone, rupees } from "../format";
import { useLoad } from "../store";
import { Table } from "./Table";

/** Every account with its bookings. Loads them from /api/admin/customers. */
export function Customers() {
  const { data, error } = useLoad(() => get<{ id: number; email: string | null; phone: string | null; name: string | null; role: string; bookings: number; depositsPaid: number; createdAt: string; lastLoginAt: string | null }[]>("/admin/customers"));
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  return <Table head={["Customer", "Paid bookings", "Deposits paid", "Joined", "Last login"]} empty="No customers yet.">
    {data.map((x) => ({ ...x, phone: x.phone && localPhone(x.phone) })).map((c) => <tr key={c.id}><td>{c.name ?? c.email ?? c.phone}{c.name && c.email && <small>{c.email}</small>}{(c.name || c.email) && c.phone && <small>{c.phone}</small>}{c.role === "ADMIN" && <small>Admin</small>}</td>
      <td className="num">{c.bookings}</td><td className="num">{rupees(c.depositsPaid)}</td><td>{dateTime(c.createdAt)}</td><td>{c.lastLoginAt ? dateTime(c.lastLoginAt) : "Not yet"}</td></tr>)}
  </Table>;
}
