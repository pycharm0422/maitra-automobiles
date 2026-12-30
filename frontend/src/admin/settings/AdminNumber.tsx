import { useState } from "react";
import { api } from "../../api";
import { CodeStep } from "../../auth/CodeStep";
import { localPhone } from "../../format";
import { useStore } from "../../store";
import type { AdminSettings } from "./Settings";

/** The mobile number whose owner can use the dashboard. */
export function AdminNumber({ number, change }: { number: string; change: (s: AdminSettings) => void }) {
  const { config, refresh } = useStore();
  const [open, setOpen] = useState(false);
  const [saved, setSaved] = useState(false);
  return <section>
    <h2>Admin</h2>
    <p>Whoever logs in with the admin mobile number can use this dashboard.</p>
    <div className="setting"><div><strong>Admin mobile number</strong><span>{number ? localPhone(number) : "Not set"}</span></div>
      {config?.mobileCodes && <button className="link" onClick={() => { setOpen(!open); setSaved(false); }}>{open ? "Cancel" : "Change"}</button>}</div>
    {config && !config.mobileCodes && <p className="muted">To change it, first connect an SMS company, so that we can send a code to the new number.</p>}
    {saved && <p className="notice" role="status">Saved. Use the new number the next time you log in.</p>}
    {open && <CodeStep way="mobile" send="Send a code to the new number" finish="Save admin number" confirm={async (contact, code) => {
      change(await api<AdminSettings>("PUT", "/admin/settings/admin-phone", { contact, code }));
      setOpen(false);
      setSaved(true);
      await refresh();
    }}>
      <p>The old number stops being an admin at once. If the new number already has an account here, that account becomes the admin.</p>
    </CodeStep>}
  </section>;
}
