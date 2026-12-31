import { useState } from "react";
import { api } from "../../api";
import { Problem } from "../../components";
import { useStore, useWork } from "../../store";
import type { AdminSettings, LoginWays } from "./Settings";

const CHOICES: [LoginWays, string][] = [["BOTH", "Email or mobile number"], ["EMAIL", "Email only"], ["MOBILE", "Mobile number only"]];

/** What customers can log in and sign up with. It is saved as soon as it is chosen. */
export function LoginChoice({ value, change }: { value: LoginWays; change: (s: AdminSettings) => void }) {
  const { config, loadConfig } = useStore();
  const { busy, problem, run } = useWork();
  const [saved, setSaved] = useState(false);
  /** Saves the choice through the API. Calls loadConfig so that the login window changes too. */
  const choose = (loginWays: LoginWays) => {
    setSaved(false);
    run(async () => {
      change(await api<AdminSettings>("PUT", "/admin/settings/login-ways", { loginWays }));
      await loadConfig();
      setSaved(true);
    });
  };
  return <section>
    <h2>Login and sign-up</h2>
    <fieldset disabled={busy}>
      <legend>Customers log in with</legend>
      {CHOICES.map(([key, text]) => <label className="check" key={key}><input type="radio" name="ways" checked={value === key} onChange={() => choose(key)} /><span>{text}</span></label>)}
    </fieldset>
    {config && !config.mobileCodes && <p className="muted">Mobile numbers work once an SMS company is connected. Until then, customers log in by email.</p>}
    <Problem>{problem}</Problem>
    {saved && <p className="notice" role="status">Saved. The login window has changed.</p>}
  </section>;
}
