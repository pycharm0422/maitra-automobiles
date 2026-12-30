import { get } from "../api";
import { Problem, Waiting } from "../components";
import { dateTime, rupees } from "../format";
import { useLoad } from "../store";
import { Table } from "./Table";

export function Customers() {
  const { data, error } = useLoad(() => get<{ email: string; name: string | null; role: string; bookings: number; depositsPaid: number; createdAt: string; lastLoginAt: string }[]>("/admin/customers"));
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  return <Table head={["Customer", "Paid bookings", "Deposits paid", "Joined", "Last login"]} empty="No customers yet.">
    {data.map((c) => <tr key={c.email}><td>{c.name ?? c.email}{c.name && <small>{c.email}</small>}{c.role === "ADMIN" && <small>Admin</small>}</td>
      <td className="num">{c.bookings}</td><td className="num">{rupees(c.depositsPaid)}</td><td>{dateTime(c.createdAt)}</td><td>{dateTime(c.lastLoginAt)}</td></tr>)}
  </Table>;
}
