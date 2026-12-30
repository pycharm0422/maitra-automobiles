import { useState, type FormEvent, type ReactNode } from "react";
import { api } from "../api";
import { Field, Flag, Problem } from "../components";
import { useWork } from "../store";

export type Way = "email" | "mobile";
export const WAYS: Record<Way, { label: string; name: string }> = {
  email: { label: "Email", name: "email" }, mobile: { label: "Mobile number", name: "mobile number" },
};

export function ContactField({ way, value, change }: { way: Way; value: string; change: (v: string) => void }) {
  return <Field label={WAYS[way].label} hint={way === "email" ? "Gmail or any other email" : undefined}>
    {way === "email" ? <input key="email" type="email" autoComplete="email" value={value} onChange={(e) => change(e.target.value)} required />
      : <span className="phone"><b><Flag />+91</b><input key="mobile" type="tel" autoComplete="tel-national" placeholder="Enter phone number" value={value} onChange={(e) => change(e.target.value)} required /></span>}
  </Field>;
}

/**
 * Two steps that every one-time code needs: ask for the contact and send a code, then check the code.
 * What the right code does is up to the page, through "confirm".
 */
export function CodeStep({ way, send, finish, confirm, children }: {
  way: Way; send: ReactNode; finish: string; confirm: (contact: string, code: string) => Promise<void>; children?: ReactNode;
}) {
  const [contact, setContact] = useState("");
  const [sent, setSent] = useState<{ testCode: string | null }>();
  const { busy, problem, setProblem, run } = useWork();
  const ask = (e: FormEvent) => {
    e.preventDefault();
    run(async () => setSent(await api<{ testCode: string | null }>("POST", "/auth/code", { contact })));
  };
  const check = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const code = String(new FormData(e.currentTarget).get("code"));
    run(() => confirm(contact, code));
  };
  // The first form stays in the page while hidden, so what was typed in it is still there after "Change".
  return <>
    <form onSubmit={ask} hidden={!!sent}>
      {children}
      <ContactField way={way} value={contact} change={setContact} />
      {!sent && <Problem>{problem}</Problem>}
      <button className="button wide" disabled={busy || !contact.trim()}>{send}</button>
    </form>
    {sent && <form className="code-step" onSubmit={check}>
      <p>We sent a 6-digit code to <strong>{contact}</strong>. It works for 10 minutes.</p>
      {sent.testCode && <p className="notice">Development mode: the code is always <strong>{sent.testCode}</strong>, and nothing is really sent.</p>}
      <Field label="6-digit code">
        <input className="code" name="code" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} title="6 digits" required autoFocus />
      </Field>
      <Problem>{problem}</Problem>
      <button className="button wide" disabled={busy}>{finish}</button>
      <button type="button" className="link" onClick={() => { setSent(undefined); setProblem(""); }}>Change the {WAYS[way].name} or get a new code</button>
    </form>}
  </>;
}

/** Tabs for choosing between things such as email and mobile. */
export function Choice<T extends string>({ label, options, value, change }: { label: string; options: [T, string][]; value: T; change: (v: T) => void }) {
  return <div className="choice" role="group" aria-label={label}>
    {options.map(([key, text]) => <button type="button" key={key} aria-pressed={value === key} onClick={() => change(key)}>{text}</button>)}
  </div>;
}
