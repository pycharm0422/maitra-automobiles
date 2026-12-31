import { useState, type ChangeEvent, type FormEvent } from "react";
import { api, get, message, type Vehicle } from "../api";
import { Field, Problem, VehiclePicture, Waiting } from "../components";
import { CATEGORIES, fullName, rupees, summary } from "../format";
import { useLoad } from "../store";
import { shrink } from "./shrink";
import { Table } from "./Table";

/** The table of vehicles, or the form while one is being added or changed. */
export function AdminVehicles() {
  const { data, error, setData, reload } = useLoad(() => get<Vehicle[]>("/vehicles"));
  const [editing, setEditing] = useState<Vehicle | "new" | null>(null);
  const [problem, setProblem] = useState("");
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  if (editing) return <VehicleForm vehicle={editing === "new" ? null : editing} close={() => { setEditing(null); reload(); }} created={setEditing} />;

  /** Deletes a vehicle through the API, after a question, and takes it out of the table. */
  async function remove(v: Vehicle) {
    if (!confirm(`Delete ${fullName(v)}? Customers will no longer see it. Past bookings stay.`)) return;
    setProblem("");
    try {
      await api("DELETE", `/admin/vehicles/${v.id}`);
      setData((all) => all!.filter((x) => x.id !== v.id));
    } catch (e) {
      setProblem(message(e));
    }
  }

  return <>
    <div className="toolbar"><button className="button" onClick={() => setEditing("new")}>Add a vehicle</button></div>
    <Problem>{problem}</Problem>
    <Table head={["", "Vehicle", "Price", "Deposit", "Stock", ""]} empty="No vehicles yet. Add the first one.">
      {data.map((v) => <tr key={v.id}>
        <td className="tiny"><VehiclePicture vehicle={v} /></td>
        <td>{fullName(v)}<small>{v.modelYear}, {summary(v)}</small></td>
        <td className="num">{rupees(v.price)}</td><td className="num">{rupees(v.deposit)}</td><td className="num">{v.stock}</td>
        <td className="actions"><button className="link" aria-label={`Edit ${fullName(v)}`} onClick={() => setEditing(v)}>Edit</button>
          <button className="link danger" aria-label={`Delete ${fullName(v)}`} onClick={() => remove(v)}>Delete</button></td>
      </tr>)}
    </Table>
  </>;
}

/** Turns the text of a box into a number, or null when the box is empty. */
const optional = (text: string) => (text ? +text : null);

/** The form for one vehicle and its photos. Photos need a saved vehicle first. */
function VehicleForm({ vehicle, close, created }: { vehicle: Vehicle | null; close: () => void; created: (v: Vehicle) => void }) {
  const [current, setCurrent] = useState(vehicle);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState("");
  const [saved, setSaved] = useState(false);

  /** Does one piece of work while the buttons are off, and shows its error. */
  async function run(work: () => Promise<void>) {
    setBusy(true);
    setProblem("");
    setSaved(false);
    try {
      await work();
    } catch (e) {
      setProblem(message(e));
    }
    setBusy(false);
  }
  /** Adds or changes the vehicle through the API. Calls run, and optional for the boxes that may be empty. */
  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>;
    const input = { ...f, modelYear: +f.modelYear, kmDriven: +f.kmDriven, price: +f.price, deposit: +f.deposit, stock: +f.stock,
      rangeKm: optional(f.rangeKm), topSpeed: optional(f.topSpeed), batteryKwh: optional(f.batteryKwh), chargeHours: optional(f.chargeHours) };
    run(async () => {
      const v = await api<Vehicle>(current ? "PUT" : "POST", current ? `/admin/vehicles/${current.id}` : "/admin/vehicles", input);
      if (!current) created(v);
      setCurrent(v);
      setSaved(true);
    });
  }
  /** Adds the chosen photos one by one through the API. Calls run, and shrink to make each photo smaller first. */
  function upload(e: ChangeEvent<HTMLInputElement>) {
    const files = [...(e.target.files ?? [])];
    e.target.value = "";
    run(async () => {
      for (const file of files) {
        const form = new FormData();
        form.append("file", await shrink(file));
        setCurrent(await api<Vehicle>("POST", `/admin/vehicles/${current!.id}/images`, form));
      }
    });
  }

  const v = current;
  return (
    <div className="vehicle-form">
      <button className="link" onClick={close}>Back to all vehicles</button>
      <h2>{v ? `Edit ${fullName(v)}` : "Add a vehicle"}</h2>
      <form onSubmit={submit} onChange={() => setSaved(false)}>
        <div className="row">
          <Field label="Brand"><input name="brand" defaultValue={v?.brand} maxLength={60} required /></Field>
          <Field label="Name and model"><input name="name" defaultValue={v?.name} maxLength={120} required /></Field>
          <Field label="Colour"><input name="colour" defaultValue={v?.colour} maxLength={60} /></Field>
        </div>
        <div className="row">
          <Pick label="Scooter or bike" name="category" options={CATEGORIES} value={v?.category ?? "SCOOTER"} />
          <Field label="Model year"><input name="modelYear" type="number" min={1950} max={2100} defaultValue={v?.modelYear ?? new Date().getFullYear()} required /></Field>
          <Field label="Kilometres driven" hint="0 for a new vehicle"><input name="kmDriven" type="number" min={0} max={9999999} defaultValue={v?.kmDriven ?? 0} required /></Field>
          <Field label="In stock" hint="Not counting vehicles already booked"><input name="stock" type="number" min={0} max={9999} defaultValue={v?.stock ?? 1} required /></Field>
        </div>
        <div className="row">
          <Field label="Range (km)" hint="On one full charge"><input name="rangeKm" type="number" min={1} max={2000} defaultValue={v?.rangeKm ?? ""} /></Field>
          <Field label="Top speed (km/h)"><input name="topSpeed" type="number" min={1} max={500} defaultValue={v?.topSpeed ?? ""} /></Field>
          <Field label="Battery (kWh)"><input name="batteryKwh" type="number" min={0.1} max={999} step={0.01} defaultValue={v?.batteryKwh ?? ""} /></Field>
          <Field label="Full charge (hours)"><input name="chargeHours" type="number" min={0.1} max={99} step={0.1} defaultValue={v?.chargeHours ?? ""} /></Field>
        </div>
        <div className="row">
          <Field label="Full price (₹)"><input name="price" type="number" min={1} max={999999999} defaultValue={v?.price} required /></Field>
          <Field label="Booking deposit (₹)" hint="UPI allows up to about ₹1,00,000 in one payment"><input name="deposit" type="number" min={1} max={999999999} defaultValue={v?.deposit} required /></Field>
        </div>
        <Field label="Tagline" hint="One short line under the name, such as: Quick in traffic"><input name="tagline" defaultValue={v?.tagline} maxLength={80} /></Field>
        <Field label="Description"><textarea name="description" rows={5} maxLength={5000} defaultValue={v?.description} /></Field>
        <Problem>{problem}</Problem>
        {saved && <p className="notice" role="status">Saved.</p>}
        <button className="button" disabled={busy}>{v ? "Save changes" : "Add vehicle"}</button>
      </form>
      <h2>Photos</h2>
      {v ? <>
        <p className="muted">The first photo is shown in the list. Up to 8 photos.</p>
        <div className="photos">
          {v.imageIds.map((id) => <figure key={id}><img src={`/api/images/${id}`} alt="" />
            <button className="link danger" disabled={busy} onClick={() => run(async () => setCurrent(await api<Vehicle>("DELETE", `/admin/vehicles/${v.id}/images/${id}`)))}>Remove</button></figure>)}
        </div>
        <Field label="Add photos"><input type="file" accept="image/jpeg,image/png,image/webp" multiple disabled={busy} onChange={upload} /></Field>
      </> : <p className="muted">Add the vehicle first, then its photos.</p>}
    </div>
  );
}

/** A list to choose one value from, with its label. */
function Pick({ label, name, options, value }: { label: string; name: string; options: Record<string, string>; value?: string }) {
  return <Field label={label}><select name={name} defaultValue={value}>{Object.entries(options).map(([k, t]) => <option key={k} value={k}>{t}</option>)}</select></Field>;
}
