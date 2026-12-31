import { useState, type FormEvent } from "react";
import { api, get } from "../../api";
import { Field, Problem, Waiting } from "../../components";
import { useLoad, useWork } from "../../store";

interface EmailSettings { address: string; fromDashboard: boolean; otherwise: string }

/** The Gmail account that login codes and booking emails come from. */
export function Gmail() {
  const { data, error, setData } = useLoad(() => get<EmailSettings>("/admin/settings/email"));
  const { busy, problem, run } = useWork();
  const [open, setOpen] = useState(false);
  const [news, setNews] = useState("");
  /** Sends the account to the server, which tests it and then saves it. */
  const save = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget));
    setNews("");
    run(async () => {
      const saved = await api<EmailSettings>("PUT", "/admin/settings/email", f);
      setData(saved);
      setOpen(false);
      setNews(`Saved. We sent a test email to ${saved.address}, so please check that inbox.`);
    });
  };
  /** Removes the account through the API. */
  const stop = () => run(async () => { setData(await api<EmailSettings>("DELETE", "/admin/settings/email")); setNews("Removed."); });
  return <section>
    <h2>Email</h2>
    <p>Login codes and booking emails are sent from this Gmail account.</p>
    <Problem>{error || (!open && problem)}</Problem>
    {!data && !error && <Waiting />}
    {data && <>
      <div className="setting"><div><strong>Gmail account</strong><span>{data.address || (data.otherwise ? `Not set. Emails go to ${data.otherwise}.` : "Not set. The store cannot send email yet.")}</span></div>
        <button className="link" aria-label={open ? undefined : "Change Gmail account"} onClick={() => { setOpen(!open); setNews(""); }}>{open ? "Cancel" : data.address ? "Change" : "Set up"}</button></div>
      {news && <p className="notice" role="status">{news}</p>}
      {open && <form onSubmit={save}>
        <Field label="Gmail address"><input name="address" type="email" autoComplete="off" defaultValue={data.address} required /></Field>
        <Field label="App password" hint={data.address ? "Leave this empty to keep the current one." : "16 letters. This is not the password you log in to Gmail with."}>
          <input name="appPassword" type="password" autoComplete="new-password" required={!data.address} /></Field>
        <p className="small">To get one, turn on 2-Step Verification for the account, then create a password at <a href="https://myaccount.google.com/apppasswords" target="_blank" rel="noopener noreferrer">myaccount.google.com/apppasswords</a>.</p>
        <Problem>{problem}</Problem>
        <button className="button" disabled={busy}>{busy ? "Sending a test email…" : "Test and save"}</button>
      </form>}
      {data.fromDashboard && !open && <p className="after"><button className="link" disabled={busy} onClick={stop}>Stop using this account</button></p>}
    </>}
  </section>;
}
