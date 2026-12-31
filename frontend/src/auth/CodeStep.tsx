import { useState, type FormEvent, type ReactNode } from "react";
import { api, type Config } from "../api";
import { Field, Problem } from "../components";
import { tidyContact } from "../format";
import { useWork } from "../store";

/** "either" is one box that takes an email or a mobile number. */
export type Way = "email" | "mobile" | "either";
export const WAYS: Record<Way, { label: string; name: string }> = {
  email: { label: "Email", name: "email" }, mobile: { label: "Mobile number", name: "mobile number" },
  either: { label: "Email or mobile number", name: "email or mobile number" },
};

/** What people may log in with. An admin chooses it in the dashboard. */
export const loginWay = ({ loginWays: { email, mobile } }: Config): Way => (email && mobile ? "either" : mobile ? "mobile" : "email");

const BOXES: Record<Way, object> = {
  email: { type: "email", autoComplete: "email", placeholder: "you@gmail.com" },
  mobile: { type: "tel", autoComplete: "tel-national", placeholder: "98765 43210" },
  either: { type: "text", inputMode: "email", autoComplete: "username", autoCapitalize: "none", spellCheck: false, placeholder: "you@gmail.com or 98765 43210" },
};

/** The box for an email or mobile number. Calls tidyContact when the visitor leaves it. */
export function ContactField({ way, value, change }: { way: Way; value: string; change: (v: string) => void }) {
  return <Field label={WAYS[way].label}>
    <input {...BOXES[way]} value={value} onChange={(e) => change(e.target.value)} onBlur={() => change(tidyContact(value))} required />
  </Field>;
}

/**
 * Two steps that every one-time code needs: ask for the contact and send a code, then check the code.
 * What the right code does is up to the page, through "confirm". A page that also needs the contact keeps it in "typed".
 */
export function CodeStep({ way, send, finish, confirm, typed, children }: {
  way: Way; send: ReactNode; finish: string; confirm: (contact: string, code: string) => Promise<void>;
  typed?: [string, (v: string) => void]; children?: ReactNode;
}) {
  const own = useState("");
  const [contact, setContact] = typed ?? own;
  const [sent, setSent] = useState<{ to: string; testCode: string | null }>();
  const { busy, problem, setProblem, run } = useWork();
  /** Asks the server to send a code. Calls tidyContact, then /api/auth/code. */
  const ask = (e: FormEvent) => {
    e.preventDefault();
    const to = tidyContact(contact);
    run(async () => setSent({ to, ...await api<{ testCode: string | null }>("POST", "/auth/code", { contact: to }) }));
  };
  /** Passes the typed code to confirm, which the page gave. */
  const check = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const code = String(new FormData(e.currentTarget).get("code"));
    run(() => confirm(sent!.to, code));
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
      <p>We sent a 6-digit code to <strong>{sent.to}</strong>. It works for 10 minutes.</p>
      {sent.testCode && <p className="notice">Development mode: the code is always <strong>{sent.testCode}</strong>.</p>}
      <Field label="6-digit code">
        <input className="code" name="code" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} title="6 digits" required autoFocus />
      </Field>
      <Problem>{problem}</Problem>
      <button className="button wide" disabled={busy}>{finish}</button>
      <button type="button" className="link" onClick={() => { setSent(undefined); setProblem(""); }}>Change the {WAYS[way].name} or get a new code</button>
    </form>}
  </>;
}
