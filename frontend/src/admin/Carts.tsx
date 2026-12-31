import { get } from "../api";
import { Problem, Waiting } from "../components";
import { dateTime } from "../format";
import { useLoad } from "../store";
import { Table } from "./Table";

/** How many people have each vehicle in their cart. Loads it from /api/admin/carts. */
export function Carts() {
  const { data, error } = useLoad(() => get<{ vehicleId: number; vehicleName: string; stock: number; people: number; lastAdded: string | null }[]>("/admin/carts"));
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  return <Table head={["Vehicle", "People with it in cart", "In stock", "Last added"]} empty="No vehicles yet.">
    {data.map((c) => <tr key={c.vehicleId}><td>{c.vehicleName}</td><td className="num"><strong>{c.people}</strong></td><td className="num">{c.stock}</td><td>{c.lastAdded ? dateTime(c.lastAdded) : ""}</td></tr>)}
  </Table>;
}
