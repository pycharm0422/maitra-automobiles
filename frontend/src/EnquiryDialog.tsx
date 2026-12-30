import type { FormEvent } from "react";
import { api, type Vehicle } from "./api";
import { Field, Problem } from "./components";
import { callable, fullName } from "./format";
import { Modal } from "./Modal";
import { useStore, useWork } from "./store";

export function EnquiryDialog({ vehicle, close }: { vehicle: Vehicle; close: () => void }) {
  const { me, announce } = useStore();
  const { busy, problem, run } = useWork();
  const send = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>;
    run(async () => {
      await api("POST", "/enquiries", { ...f, email: f.email || null, vehicleId: vehicle.id });
      close();
      announce(`Thank you, ${f.name.trim()}! We have your enquiry about the ${vehicle.name} and will call you soon.`);
    });
  };
  return (
    <Modal label={`Enquire about ${fullName(vehicle)}`} close={close}>
      <form onSubmit={send}>
        <h2>Enquire about the {vehicle.name}</h2>
        <Field label="Your name"><input name="name" autoComplete="name" defaultValue={me?.name} maxLength={120} required /></Field>
        <Field label="Mobile number"><input name="phone" type="tel" autoComplete="tel" defaultValue={callable(me?.phone)} required /></Field>
        <Field label="Email (optional)"><input name="email" type="email" autoComplete="email" defaultValue={me?.email ?? ""} /></Field>
        <Field label="Your question"><textarea name="message" rows={3} maxLength={2000} required /></Field>
        <Problem>{problem}</Problem>
        <button className="button wide" disabled={busy}>Send enquiry</button>
      </form>
    </Modal>
  );
}
