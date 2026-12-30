import { useEffect, useRef, useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router";
import { api, type Vehicle } from "../api";
import { Choice, CodeStep, WAYS, type Way } from "../auth/CodeStep";
import { Arrow, Field, Problem, Waiting, useTitle } from "../components";
import { interestPopup } from "../InterestPopup";
import { Modal } from "../Modal";
import { afterLogin, useStore, useWork } from "../store";

const DONE = "/login/done";

type How = Way | "password";
const OTHER: Record<How, string> = { mobile: "Use mobile number", email: "Use email", password: "Use password" };

/** One form for everyone. A right code logs in, and opens an account first when the number or email is new. */
function LoginForm({ heading: Heading, leave }: { heading: "h1" | "h2"; leave?: () => void }) {
  const { config } = useStore();
  const navigate = useNavigate();
  const [chosen, setChosen] = useState<How>();
  if (!config) return <Waiting />;
  const ways: How[] = config.mobileCodes ? ["mobile", "email", "password"] : ["email", "password"];
  const how = chosen ?? ways[0];
  const finish = () => { leave?.(); navigate(DONE, { replace: !leave }); };
  return <div className="login">
    <Heading>Log in or sign up</Heading>
    {how === "password" ? <PasswordForm mobile={config.mobileCodes} finish={finish} leave={leave} />
      : <CodeStep key={how} way={how} send={<>Next <Arrow /></>} finish="Continue" confirm={async (contact, code) => {
        await api("POST", "/auth/verify", { contact, code });
        finish();
      }}><p className="muted">Enter your {WAYS[how].name}. If you are new, this creates your account.</p></CodeStep>}
    <div className="other-ways">{ways.filter((w) => w !== how).map((w) => <button type="button" className="link" key={w} onClick={() => setChosen(w)}>{OTHER[w]}</button>)}
      {config.googleLogin && <a href="/oauth2/authorization/google">Continue with Google</a>}</div>
  </div>;
}

/** The login window, opened from the header or by "Buy now". */
export function LoginDialog() {
  const { me, askingLogin, closeLogin } = useStore();
  if (!askingLogin || me) return null;
  return <Modal label="Log in or sign up" close={() => { afterLogin.take(); closeLogin(); }}><LoginForm heading="h2" leave={closeLogin} /></Modal>;
}

/** The same form as a page, for links and for pages that need a login. */
export function Login() {
  useTitle("Log in or sign up");
  const { me } = useStore();
  const [params] = useSearchParams();
  if (me) return <Navigate to="/" replace />;
  return (
    <section className="narrow">
      {params.get("error") === "google" && <Problem>Google sign-in did not finish. Try again, or use another way below.</Problem>}
      <LoginForm heading="h1" />
    </section>
  );
}

function PasswordForm({ mobile, finish, leave }: { mobile: boolean; finish: () => void; leave?: () => void }) {
  const { busy, problem, run } = useWork();
  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget));
    run(async () => { await api("POST", "/auth/password", f); finish(); });
  };
  return (
    <form onSubmit={submit}>
      <Field label={mobile ? "Email or mobile number" : "Email"}><input name="contact" autoComplete="username" required /></Field>
      <Field label="Password"><input name="password" type="password" autoComplete="current-password" required /></Field>
      <Problem>{problem}</Problem>
      <button className="button wide" disabled={busy}>Log in</button>
      <p className="after"><Link to="/reset" onClick={leave}>Forgot or never set a password?</Link></p>
    </form>
  );
}

/** Sets a first password, or replaces a forgotten one. */
export function ResetPassword() {
  useTitle("Choose a new password");
  const { config } = useStore();
  const navigate = useNavigate();
  const [way, setWay] = useState<Way>("email");
  const [password, setPassword] = useState("");
  return (
    <section className="narrow">
      <h1>Choose a new password</h1>
      <p>Confirm with a code, and the new password replaces the old one.</p>
      {config?.mobileCodes && <Choice label="Send my code by" options={[["email", "Code by email"], ["mobile", "Code by SMS"]]} value={way} change={setWay} />}
      <CodeStep key={way} way={way} send="Send me a code" finish="Save and log in" confirm={async (contact, code) => {
        await api("POST", "/auth/verify", { contact, code, password });
        navigate(DONE, { replace: true });
      }}>
        <Field label="New password" hint="At least 8 characters"><input type="password" autoComplete="new-password" minLength={8} maxLength={72} value={password} onChange={(e) => setPassword(e.target.value)} required /></Field>
      </CodeStep>
    </section>
  );
}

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
