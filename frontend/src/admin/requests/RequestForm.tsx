import { useState, type FormEvent } from "react";
import { api, type PayMethod } from "../../api";
import { Field, PhoneInput, Problem } from "../../components";
import { PAY_METHODS, fullName, rupees } from "../../format";
import { useStore, useWork } from "../../store";
import type { PaymentRequest } from "./types";

/** The admin books for a customer. Nobody has to log in for the customer. */
export function RequestForm({ created }: { created: (r: PaymentRequest) => void }) {
  const { vehicles, vehiclesError, loadVehicles } = useStore();
  const { busy, problem, run } = useWork();
  const [vehicleId, setVehicleId] = useState("");
  const [amount, setAmount] = useState("");
  const vehicle = vehicles?.find((v) => v.id === Number(vehicleId));

  /** Sends the form to /api/admin/requests. Then calls loadVehicles for the new stock, and created to open the request. */
  function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget));
    run(async () => {
      const r = await api<PaymentRequest>("POST", "/admin/requests", { ...f, vehicleId: Number(vehicleId), amount: Number(amount) });
      loadVehicles();
      created(r);
    });
  }

  return <form className="request-form" onSubmit={submit}>
    <Field label="Customer's name"><input name="name" autoComplete="off" maxLength={120} required /></Field>
    <Field label="Mobile number"><PhoneInput autoComplete="off" /></Field>
    <Field label="Email (optional)"><input name="email" type="email" autoComplete="off" maxLength={254} /></Field>
    <Field label="Vehicle">
      <select value={vehicleId} required onChange={(e) => {
        setVehicleId(e.target.value);
        setAmount(String(vehicles?.find((v) => v.id === Number(e.target.value))?.deposit ?? ""));
      }}>
        <option value="" disabled>Choose a vehicle</option>
        {vehicles?.map((v) => <option key={v.id} value={v.id} disabled={v.stock < 1}>{fullName(v)}, {v.stock < 1 ? "sold out" : `${v.stock} in stock`}</option>)}
      </select>
    </Field>
    <Field label="Amount to pay now, in rupees" hint={vehicle && `Full price ${rupees(vehicle.price)}`}>
      <input type="number" min={1} max={vehicle?.price} step={1} value={amount} onChange={(e) => setAmount(e.target.value)} required />
    </Field>
    <fieldset>
      <legend>How will the customer pay?</legend>
      {(Object.keys(PAY_METHODS) as PayMethod[]).map((m) => (
        <label className="check" key={m}><input type="radio" name="payMethod" value={m} defaultChecked={m === "UPI"} /><span>{PAY_METHODS[m].name}</span></label>
      ))}
    </fieldset>
    <Problem>{problem || vehiclesError}</Problem>
    <button className="button" disabled={busy}>{busy ? "Creating…" : "Create payment request"}</button>
  </form>;
}
