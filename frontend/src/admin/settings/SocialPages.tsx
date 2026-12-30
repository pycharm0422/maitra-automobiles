import { useState, type FormEvent } from "react";
import { api, type SocialLink } from "../../api";
import { Problem, Waiting } from "../../components";
import { useStore, useWork } from "../../store";

const USUAL = ["Facebook", "Instagram"];

export function SocialPages() {
  const { config } = useStore();
  return <section>
    <h2>Social pages</h2>
    <p>These links are shown on the contact page. A page without a link is not shown.</p>
    {config ? <Rows saved={config.links} /> : <Waiting />}
  </section>;
}

function Rows({ saved }: { saved: SocialLink[] }) {
  const { loadConfig } = useStore();
  const { busy, problem, run } = useWork();
  // Facebook and Instagram are always offered, even before they have a link.
  const [rows, setRows] = useState(() => [...USUAL.filter((n) => !saved.some((l) => l.name === n)).map((name) => ({ name, url: "" })), ...saved]
    .sort((a, b) => order(a.name) - order(b.name)).map((l, key) => ({ ...l, key })));
  const [done, setDone] = useState(false);
  const edit = (key: number, change: Partial<SocialLink>) => { setDone(false); setRows(rows.map((r) => (r.key === key ? { ...r, ...change } : r))); };
  const save = (e: FormEvent) => {
    e.preventDefault();
    run(async () => {
      await api("PUT", "/admin/settings/links", { links: rows.filter((r) => r.url.trim()).map(({ name, url }) => ({ name, url })) });
      await loadConfig();
      setDone(true);
    });
  };
  return <form onSubmit={save}>
    {rows.map((r, n) => <div className="link-row" key={r.key}>
      <input aria-label={`Name of page ${n + 1}`} placeholder="Name, such as YouTube" value={r.name} maxLength={40} required={!!r.url.trim()} onChange={(e) => edit(r.key, { name: e.target.value })} />
      <input aria-label={`Link of ${r.name || `page ${n + 1}`}`} placeholder="Paste the page's link" inputMode="url" value={r.url} maxLength={300} onChange={(e) => edit(r.key, { url: e.target.value })} />
      <button type="button" className="link" aria-label={`Remove ${r.name || `page ${n + 1}`}`} onClick={() => { setDone(false); setRows(rows.filter((x) => x.key !== r.key)); }}>Remove</button>
    </div>)}
    <p><button type="button" className="link" onClick={() => setRows([...rows, { name: "", url: "", key: Math.max(-1, ...rows.map((r) => r.key)) + 1 }])}>Add another page</button></p>
    <Problem>{problem}</Problem>
    {done && <p className="notice" role="status">Saved. The contact page shows them now.</p>}
    <button className="button" disabled={busy}>Save social pages</button>
  </form>;
}

const order = (name: string) => { const i = USUAL.indexOf(name); return i < 0 ? USUAL.length : i; };
