import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router";
import { api } from "../api";
import { CodeStep, WAYS, type Way } from "../auth/CodeStep";
import { Field, Problem, useTitle } from "../components";
import { tidyContact } from "../format";
import { afterLogin, useStore, useWork } from "../store";

/** The page with the customer's name, contacts and password. */
export function Account() {
  useTitle("My account");
  const { me, config, refresh, logout } = useStore();
  const { busy, problem, run } = useWork();
  const navigate = useNavigate();
  const [saved, setSaved] = useState(false);
  if (!me) return null;
  /** Saves the name through the API. Calls refresh so that the whole store knows it. */
  const rename = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const name = new FormData(e.currentTarget).get("name");
    run(async () => { await api("PUT", "/account/name", { name }); await refresh(); setSaved(true); });
  };
  // Leaving first keeps this page from asking the visitor to log in again and come back.
  const leave = async () => { await navigate("/"); await logout(); };
  return (
    <section className="narrow">
      <h1>My account</h1>
      <p><Link to="/bookings">My bookings</Link></p>
      <form onSubmit={rename} onChange={() => setSaved(false)}>
        <Field label="Full name"><input name="name" autoComplete="name" defaultValue={me.name} maxLength={120} required /></Field>
        <Problem>{problem}</Problem>
        {saved && <p className="notice" role="status">Saved.</p>}
        <button className="button quiet" disabled={busy}>Save name</button>
      </form>
      <h2>Contact and password</h2>
      <ContactRow way="email" current={me.email} />
      {(config?.mobileCodes || me.phone) && <ContactRow way="mobile" current={me.phone} />}
      <div className="setting"><div><strong>Password</strong><span>{me.hasPassword ? "Set" : "Not set"}</span></div>
        <Link to="/reset" onClick={() => afterLogin.set("/account")}>{me.hasPassword ? "Change" : "Set one"}</Link></div>
      <button className="button quiet wide" onClick={leave}>Log out</button>
    </section>
  );
}

/** A new email or number is saved only after its code is right. */
function ContactRow({ way, current }: { way: Way; current: string | null }) {
  const { refresh } = useStore();
  const [open, setOpen] = useState(false);
  return <>
    <div className="setting"><div><strong>{WAYS[way].label}</strong><span>{current ? tidyContact(current) : "Not added"}</span></div>
      <button className="link" aria-label={open ? undefined : `${current ? "Change" : "Add"} ${WAYS[way].name}`} onClick={() => setOpen(!open)}>{open ? "Cancel" : current ? "Change" : "Add"}</button></div>
    {open && <CodeStep way={way} send="Send me a code" finish={`Save ${WAYS[way].name}`} confirm={async (contact, code) => {
      await api("PUT", "/account/contact", { contact, code });
      await refresh();
      setOpen(false);
    }} />}
  </>;
}
