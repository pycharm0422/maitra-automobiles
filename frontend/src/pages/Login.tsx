import { useEffect, useRef, useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router";
import { api, type Vehicle } from "../api";
import { CodeStep, ContactField, WAYS, loginWay, type Way } from "../auth/CodeStep";
import { Arrow, Field, Problem, Waiting, useTitle } from "../components";
import { tidyContact } from "../format";
import { interestPopup } from "../InterestPopup";
import { Modal } from "../Modal";
import { afterLogin, useStore, useWork } from "../store";

const DONE = "/login/done";

/** One form for everyone. A right code logs in, and opens an account first when the number or email is new. */
function LoginForm({ heading: Heading, leave }: { heading: "h1" | "h2"; leave?: () => void }) {
  const { config } = useStore();
  const navigate = useNavigate();
  const typed = useState("");
  const [withPassword, setWithPassword] = useState(false);
  if (!config) return <Waiting />;
  const way = loginWay(config);
  /** Closes the window if there is one, and goes to the last step of logging in. */
  const finish = () => { leave?.(); navigate(DONE, { replace: !leave }); };
  return <div className="login">
    <Heading>Log in or sign up</Heading>
    {withPassword ? <PasswordForm way={way} typed={typed} finish={finish} leave={leave} />
      : <CodeStep way={way} typed={typed} send={<>Next <Arrow /></>} finish="Continue" confirm={async (contact, code) => {
        await api("POST", "/auth/verify", { contact, code });
        finish();
      }}><p className="muted">Enter your {WAYS[way].name} and we will send you a code. If you are new, this creates your account.</p></CodeStep>}
    <div className="other-ways"><button type="button" className="link" onClick={() => setWithPassword(!withPassword)}>{withPassword ? "Use a code" : "Use password"}</button>
      {config.googleLogin && <a href="/oauth2/authorization/google">Continue with Google</a>}</div>
  </div>;
}

/** The login window, opened from the header or by "Buy now". */
export function LoginDialog() {
  const { me, askingLogin, closeLogin } = useStore();
  const navigate = useNavigate();
  // Someone who is logged in already never sees the window, and goes straight on.
  useEffect(() => {
    if (!askingLogin || !me) return;
    closeLogin();
    navigate(DONE);
  }, [askingLogin, me, closeLogin, navigate]);
  if (!askingLogin || me !== null) return null;
  return <Modal label="Log in or sign up" close={() => { afterLogin.take(); closeLogin(); }}><LoginForm heading="h2" leave={closeLogin} /></Modal>;
}

/** The same form as a page, for links and for pages that need a login. */
export function Login() {
  useTitle("Log in or sign up");
  const { me, refresh } = useStore();
  const [params] = useSearchParams();
  // The visitor may have logged in on another tab.
  useEffect(() => { refresh(); }, [refresh]);
  if (me === undefined) return <Waiting />;
  if (me) return <Navigate to={DONE} replace />;
  return (
    <section className="narrow">
      {params.get("error") === "google" && <Problem>Google sign-in did not finish. Try again, or use another way below.</Problem>}
      <LoginForm heading="h1" />
    </section>
  );
}

/** The form for people who log in with a password. */
function PasswordForm({ way, typed: [contact, setContact], finish, leave }: { way: Way; typed: [string, (v: string) => void]; finish: () => void; leave?: () => void }) {
  const { busy, problem, run } = useWork();
  /** Sends the password to /api/auth/password. Calls tidyContact before it, and finish after it. */
  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const password = new FormData(e.currentTarget).get("password");
    run(async () => { await api("POST", "/auth/password", { contact: tidyContact(contact), password }); finish(); });
  };
  return (
    <form onSubmit={submit}>
      <ContactField way={way} value={contact} change={setContact} />
      <Field label="Password"><input name="password" type="password" autoComplete="current-password" required /></Field>
      <Problem>{problem}</Problem>
      <button className="button wide" disabled={busy}>Log in</button>
      <p className="after"><Link to="/reset" onClick={leave}>Forgot or never set a password?</Link></p>
    </form>
  );
}

/** Sets a first password, or replaces a forgotten one. Someone who is logged in stays in their own account. */
export function ResetPassword() {
  useTitle("Choose a new password");
  const { config, me } = useStore();
  const navigate = useNavigate();
  const [password, setPassword] = useState("");
  if (!config) return <Waiting />;
  return (
    <section className="narrow">
      <h1>Choose a new password</h1>
      <p>{me ? `Confirm with a code. The ${WAYS[loginWay(config)].name} you enter is saved in this account, and you can log in with it and the new password.`
        : "Confirm with a code, and the new password replaces the old one."}</p>
      <CodeStep way={loginWay(config)} send="Send me a code" finish={me ? "Save password" : "Save and log in"} confirm={async (contact, code) => {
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
