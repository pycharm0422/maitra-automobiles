import { useState } from "react";
import { api, get, message } from "../api";
import { Problem, Waiting } from "../components";
import { dateTime, dial, localPhone } from "../format";
import { useLoad } from "../store";
import { Table } from "./Table";

interface EnquiryRow {
  id: number; kind: "QUESTION" | "INTEREST"; pincode: string | null; vehicleName: string | null; name: string; phone: string; email: string | null; message: string; status: string; createdAt: string;
}

/** The table of enquiries. Loads them from /api/admin/enquiries. */
export function Enquiries() {
  const { data, error, setData } = useLoad(() => get<EnquiryRow[]>("/admin/enquiries"));
  const [problem, setProblem] = useState("");
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  /** Changes the status of an enquiry through the API and in the table. */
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
          <td>{e.name}<small><a href={dial(e.phone)}>{localPhone(e.phone)}</a></small>{e.email && <small>{e.email}</small>}{e.pincode && <small>PIN {e.pincode}</small>}</td>
          <td>{e.vehicleName ?? "Not decided"}</td><td className="wrap">{e.kind === "INTEREST" ? "Interested, asked for a call" : e.message}</td>
          <td><select aria-label={`Status of enquiry from ${e.name}`} value={e.status} onChange={(x) => change(e.id, x.target.value)}>
            <option value="NEW">New</option><option value="CONTACTED">Contacted</option><option value="CLOSED">Closed</option>
          </select></td>
        </tr>
      ))}
    </Table>
  </>;
}
