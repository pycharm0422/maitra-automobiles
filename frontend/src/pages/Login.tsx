import { useEffect, useRef, useState, type FormEvent } from "react";
import { Navigate, useNavigate, useSearchParams } from "react-router";
import { api, message, type Vehicle } from "../api";
import { Field, Problem, Waiting, useTitle } from "../components";
import { afterLogin, useStore } from "../store";

export function Login() {
  useTitle("Log in");
  const { config, me } = useStore();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [email, setEmail] = useState("");
  const [sent, setSent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState(params.get("error") === "google" ? "Google sign-in did not finish. Try again, or use an email code." : "");

  if (me && !busy) return <Navigate to="/" replace />;

  async function run(work: () => Promise<void>) {
    setBusy(true);
    setProblem("");
    try {
      await work();
    } catch (e) {
      setProblem(message(e));
    }
    setBusy(false);
  }
  const sendCode = (e: FormEvent) => {
    e.preventDefault();
    run(async () => { await api("POST", "/auth/code", { email }); setSent(true); });
  };
  const verify = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const code = String(new FormData(e.currentTarget).get("code"));
    run(async () => { await api("POST", "/auth/verify", { email, code }); navigate("/login/done", { replace: true }); });
  };

  return (
    <section className="narrow">
      <h1>Log in</h1>
      {!sent ? <>
        {config?.googleLogin && <><a className="button quiet wide" href="/oauth2/authorization/google">Continue with Google</a><p className="or">or</p></>}
        <form onSubmit={sendCode}>
          <Field label="Email" hint="We will email you a 6-digit code. You do not need a password.">
            <input type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoFocus />
          </Field>
          <Problem>{problem}</Problem>
          <button className="button wide" disabled={busy}>Email me a code</button>
        </form>
      </> : <form onSubmit={verify}>
        <p>We sent a code to <strong>{email}</strong>. It works for 10 minutes.</p>
        <Field label="6-digit code">
          <input className="code" name="code" inputMode="numeric" autoComplete="one-time-code" pattern="\d{6}" maxLength={6} title="6 digits" required autoFocus />
        </Field>
        <Problem>{problem}</Problem>
        <button className="button wide" disabled={busy}>Log in</button>
        <button type="button" className="link" onClick={() => { setSent(false); setProblem(""); }}>Use another email or get a new code</button>
      </form>}
    </section>
  );
}

/** Both ways of logging in end here. It adds the vehicle the visitor had chosen, then goes back to where they were. */
export function LoginDone() {
  const { refresh } = useStore();
  const navigate = useNavigate();
  const started = useRef(false);
  useEffect(() => {
    if (started.current) return;
    started.current = true;
    const { next, vehicleId } = afterLogin.take();
    (async () => {
      if (vehicleId) await api<Vehicle[]>("PUT", `/cart/${vehicleId}`).catch(() => {});
      await refresh();
      navigate(next, { replace: true });
    })();
  }, [navigate, refresh]);
  return <Waiting />;
}
