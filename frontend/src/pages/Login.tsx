import { useEffect, useRef, useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router";
import { api, type Vehicle } from "../api";
import { Choice, CodeStep, type Way } from "../auth/CodeStep";
import { Field, Problem, Waiting, useTitle } from "../components";
import { interestPopup } from "../InterestPopup";
import { afterLogin, useStore, useWork } from "../store";

const DONE = "/login/done";

export function Login() {
  useTitle("Log in");
  const { config, me } = useStore();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [how, setHow] = useState<"password" | Way>("password");
  if (me) return <Navigate to="/" replace />;
  const options: ["password" | Way, string][] = [["password", "Password"], ["email", "Email code"]];
  if (config?.mobileCodes) options.push(["mobile", "Mobile code"]);

  return (
    <section className="narrow">
      <h1>Log in</h1>
      {params.get("error") === "google" && <Problem>Google sign-in did not finish. Try again, or use another way below.</Problem>}
      <Choice label="How to log in" options={options} value={how} change={setHow} />
      {how === "password" ? <PasswordForm mobile={config?.mobileCodes} />
        : <CodeStep key={how} way={how} send="Send me a code" finish="Log in" confirm={async (contact, code) => {
          await api("POST", "/auth/verify", { contact, code });
          navigate(DONE, { replace: true });
        }} />}
      {config?.googleLogin && <><p className="or">or</p><a className="button quiet wide" href="/oauth2/authorization/google">Continue with Google</a></>}
      <p className="after">New here? <Link to="/register">Create an account</Link></p>
    </section>
  );
}

function PasswordForm({ mobile }: { mobile?: boolean }) {
  const navigate = useNavigate();
  const { busy, problem, run } = useWork();
  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget));
    run(async () => { await api("POST", "/auth/password", f); navigate(DONE, { replace: true }); });
  };
  return (
    <form onSubmit={submit}>
      <Field label={mobile ? "Email or mobile number" : "Email"}><input name="contact" autoComplete="username" required /></Field>
      <Field label="Password"><input name="password" type="password" autoComplete="current-password" required /></Field>
      <Problem>{problem}</Problem>
      <button className="button wide" disabled={busy}>Log in</button>
      <p className="after"><Link to="/reset">Forgot your password?</Link></p>
    </form>
  );
}

/** Creating an account and choosing a new password are the same steps. Only creating one asks for a name. */
function PasswordSetup({ title, intro, finish, askName }: { title: string; intro: string; finish: string; askName?: boolean }) {
  useTitle(title);
  const { config } = useStore();
  const navigate = useNavigate();
  const [way, setWay] = useState<Way>("email");
  const [name, setName] = useState("");
  const [password, setPassword] = useState("");
  return (
    <section className="narrow">
      <h1>{title}</h1>
      <p>{intro}</p>
      {config?.mobileCodes && <Choice label="Send my code by" options={[["email", "Code by email"], ["mobile", "Code by SMS"]]} value={way} change={setWay} />}
      <CodeStep key={way} way={way} send="Send me a code" finish={finish} confirm={async (contact, code) => {
        await api("POST", "/auth/verify", { contact, code, name: askName ? name : null, password });
        navigate(DONE, { replace: true });
      }}>
        {askName && <Field label="Full name"><input autoComplete="name" maxLength={120} value={name} onChange={(e) => setName(e.target.value)} required /></Field>}
        <Field label={askName ? "Password" : "New password"} hint="At least 8 characters"><input type="password" autoComplete="new-password" minLength={8} maxLength={72} value={password} onChange={(e) => setPassword(e.target.value)} required /></Field>
      </CodeStep>
    </section>
  );
}

export function Register() {
  const { me } = useStore();
  if (me) return <Navigate to="/" replace />;
  return <>
    <PasswordSetup title="Create an account" intro="We will send a code to check that the email or number is yours." finish="Create account" askName />
    <p className="narrow after">Already have an account? <Link to="/login">Log in</Link></p>
  </>;
}

export const ResetPassword = () => <PasswordSetup title="Choose a new password" intro="Confirm with a code, and the new password replaces the old one." finish="Save and log in" />;

/** Every way of logging in ends here. It adds the vehicle the visitor had chosen, then goes back to where they were. */
export function LoginDone() {
  const { me, refresh } = useStore();
  const navigate = useNavigate();
  const started = useRef(false);
  useEffect(() => {
    if (started.current) return;
    started.current = true;
    // Changing a password while logged in also passes through here, and that is not a new login.
    if (!me) interestPopup.afterLogin();
    const { next, vehicleId } = afterLogin.take();
    (async () => {
      if (vehicleId) await api<Vehicle[]>("PUT", `/cart/${vehicleId}`).catch(() => {});
      await refresh();
      navigate(next, { replace: true });
    })();
  }, [me, navigate, refresh]);
  return <Waiting />;
}
