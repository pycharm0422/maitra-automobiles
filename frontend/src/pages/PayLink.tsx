import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useNavigate, useParams, useSearchParams } from "react-router";
import { api, get, message } from "../api";
import { Problem, Waiting, useTitle } from "../components";
import { tidyContact } from "../format";
import { useStore } from "../store";

interface LinkView { number: string; customerName: string }

/**
 * The page behind the link in an email or WhatsApp message. The code in the link signs the customer in, and registers them
 * first when they are new. Then it opens their booking, where they pay.
 */
export function PayLinkPage() {
  const { token = "" } = useParams();
  const [params] = useSearchParams();
  const { me, refresh } = useStore();
  const navigate = useNavigate();
  const [problem, setProblem] = useState("");
  const [other, setOther] = useState<LinkView>();
  const started = useRef(false);
  useTitle("Your booking");

  /** Shows the booking in place of this page, so that the Back button does not use the link again. */
  const show = useCallback((b: LinkView) => navigate(`/bookings/${b.number}`, { replace: true }), [navigate]);

  /** Sends the code to the server, which starts the session. Calls refresh so that the rest of the store knows about it. */
  const signIn = useCallback(async () => {
    try {
      const b = await api<LinkView>("POST", `/pay-link/${token}/login`, { otp: params.get("otp"), via: params.get("via")?.toUpperCase() });
      await refresh();
      show(b);
    } catch (e) {
      setOther(undefined);
      setProblem(message(e));
    }
  }, [token, params, refresh, show]);

  /** Someone who is logged in goes straight to the booking if it is theirs. Otherwise they choose, and stay logged in until then. */
  const open = useCallback(async () => {
    if (!me) return signIn();
    try {
      const b = await get<LinkView>(`/pay-link/${token}`);
      await get(`/bookings/${b.number}`).then(() => show(b), () => setOther(b));
    } catch (e) {
      setProblem(message(e));
    }
  }, [me, token, signIn, show]);

  // The code works once, so this must run once.
  useEffect(() => {
    if (me === undefined || started.current) return;
    started.current = true;
    open();
  }, [me, open]);

  const who = me && (me.name || tidyContact(me.email ?? me.phone ?? ""));
  if (problem) return <section className="narrow">
    <h1>This link does not work any more</h1>
    <Problem>{problem}</Problem>
    <p>A link works once, for 10 minutes. Ask the store to send it again. If you have opened it before, log in to see your booking.</p>
    <Link className="button" to="/login">Log in</Link>
  </section>;
  if (other && me) return <section className="narrow">
    <h1>This link is for {other.customerName}</h1>
    <p>You are logged in as {who}. If you continue, you will be logged out of that account in this browser.</p>
    <p><button className="button wide" onClick={signIn}>Continue as {other.customerName}</button></p>
    <Link to="/">Stay logged in as {who}</Link>
  </section>;
  return <Waiting />;
}
