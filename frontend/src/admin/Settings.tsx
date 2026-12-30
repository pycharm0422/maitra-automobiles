import { useState } from "react";
import { api, get } from "../api";
import { CodeStep } from "../auth/CodeStep";
import { Problem, Waiting } from "../components";
import { useLoad, useStore } from "../store";

interface AdminSettings { adminPhone: string }

export function Settings() {
  const { config, refresh } = useStore();
  const { data, error, setData } = useLoad(() => get<AdminSettings>("/admin/settings"));
  const [open, setOpen] = useState(false);
  const [saved, setSaved] = useState(false);
  if (error) return <Problem>{error}</Problem>;
  if (!data) return <Waiting />;
  return (
    <div className="settings">
      <p>Whoever logs in with the admin mobile number can use this dashboard.</p>
      <div className="setting"><div><strong>Admin mobile number</strong><span>{data.adminPhone || "Not set"}</span></div>
        {config?.mobileCodes && <button className="link" onClick={() => { setOpen(!open); setSaved(false); }}>{open ? "Cancel" : "Change"}</button>}</div>
      {config && !config.mobileCodes && <p className="muted">To change it, first connect an SMS company, so that we can send a code to the new number.</p>}
      {saved && <p className="notice" role="status">Saved. Use the new number the next time you log in.</p>}
      {open && <CodeStep way="mobile" send="Send a code to the new number" finish="Save admin number" confirm={async (contact, code) => {
        setData(await api<AdminSettings>("PUT", "/admin/settings/admin-phone", { contact, code }));
        setOpen(false);
        setSaved(true);
        await refresh();
      }}>
        <p>The old number stops being an admin at once. If the new number already has an account here, that account becomes the admin.</p>
      </CodeStep>}
    </div>
  );
}
