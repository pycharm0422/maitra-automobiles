import { useEffect, useState, type FormEvent } from "react";
import { Link, useLocation } from "react-router";
import { api, type Category } from "./api";
import { Flag, PhoneInput, Problem } from "./components";
import { KINDS, callable } from "./format";
import { Modal } from "./Modal";
import scooter from "./photos/scooter-silver.webp";
import { useStore, useWork } from "./store";

const DELAY = 10_000;
const KEY = "interest-popup-at";

/** Remembers when to show the form. It is kept outside React so that a page refresh does not restart the wait. */
export const interestPopup = {
  afterLogin: () => sessionStorage.setItem(KEY, String(Date.now() + DELAY)),
  due: () => Number(sessionStorage.getItem(KEY)) || null,
  done: () => sessionStorage.removeItem(KEY),
};

/** Someone who is paying or working in the dashboard is not interrupted. The form waits until they leave that page. */
const BUSY_PAGES = ["/checkout", "/bookings/", "/admin", "/login"];

/** Opens once, 10 seconds after someone joins. People who log in again already know us, so it leaves them alone. */
export function InterestPopup() {
  const { me } = useStore();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);

  useEffect(() => {
    const due = interestPopup.due();
    if (me && !me.newcomer) interestPopup.done();
    if (!me?.newcomer || !due || BUSY_PAGES.some((p) => pathname.startsWith(p))) return;
    let timer: number;
    /** Opens the form, or tries again in 3 seconds while another window is open. Calls interestPopup.done so that it opens once. */
    const show = () => {
      if (document.querySelector("dialog[open]")) {
        timer = window.setTimeout(show, 3000);
        return;
      }
      interestPopup.done();
      setOpen(true);
    };
    timer = window.setTimeout(show, Math.max(due - Date.now(), 1000));
    return () => clearTimeout(timer);
  }, [me, pathname]);

  return open ? <InterestForm close={() => setOpen(false)} /> : null;
}

/** The "Still deciding?" form inside the pop-up window. */
function InterestForm({ close }: { close: () => void }) {
  const { me, vehicles, announce } = useStore();
  const { busy, problem, run } = useWork();
  /** Sends the form to /api/enquiries/interest. Then calls close and announce to thank the customer. */
  const send = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>;
    run(async () => {
      await api("POST", "/enquiries/interest", { ...f, vehicleId: Number(f.vehicleId) || null });
      close();
      announce(`Thank you, ${f.name.trim()}! We have your details and will call you soon to help you choose.`);
    });
  };
  return (
    <Modal label="Get a call from us" className="interest" close={close}>
      <div className="interest-art"><img src={scooter} alt="" /></div>
      <form className="interest-form" onSubmit={send}>
        <h2>Still deciding?</h2>
        <p>Share your details and we will call to help you choose.</p>
        <input name="name" aria-label="Name" placeholder="Name" autoComplete="name" defaultValue={me?.name} maxLength={120} required />
        <div className="flagged"><Flag /><PhoneInput aria-label="Phone number" placeholder="Phone number" defaultValue={callable(me?.phone)} /></div>
        <input name="pincode" aria-label="PIN code" placeholder="PIN code" inputMode="numeric" autoComplete="postal-code" pattern="[1-9][0-9]{5}" title="6 digits" maxLength={6} required />
        <select name="vehicleId" aria-label="Product interested in" defaultValue="" required>
          <option value="" disabled>Product interested in</option>
          {(Object.keys(KINDS) as Category[]).map((c) => <optgroup key={c} label={KINDS[c].plural}>
            {vehicles?.filter((v) => v.category === c).map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
          </optgroup>)}
          <option value="0">Not decided yet</option>
        </select>
        <Problem>{problem}</Problem>
        <button className="button wide" disabled={busy}>I am interested</button>
        <p className="small">By sending this you agree to a call from us and to our <Link to="/pages/terms" onClick={close}>terms</Link>.</p>
      </form>
    </Modal>
  );
}
