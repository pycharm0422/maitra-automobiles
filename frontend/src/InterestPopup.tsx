import { useEffect, useState, type FormEvent } from "react";
import { Link, useLocation } from "react-router";
import { api, type Category } from "./api";
import { Problem } from "./components";
import { Drawing } from "./drawings";
import { KINDS } from "./format";
import { Modal } from "./Modal";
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

/** Opens once for each login, 10 seconds after it. */
export function InterestPopup() {
  const { me } = useStore();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);

  useEffect(() => {
    const due = interestPopup.due();
    if (!me || !due || BUSY_PAGES.some((p) => pathname.startsWith(p))) return;
    let timer: number;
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

function InterestForm({ close }: { close: () => void }) {
  const { me, vehicles } = useStore();
  const { busy, problem, run } = useWork();
  const [sent, setSent] = useState(false);
  const send = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>;
    run(async () => {
      await api("POST", "/enquiries/interest", { ...f, vehicleId: Number(f.vehicleId) || null });
      setSent(true);
    });
  };
  return (
    <Modal label="Get a call from us" className="interest" close={close}>
      <div className="interest-art" aria-hidden="true">
        <Drawing vehicle={{ category: "SCOOTER", colour: "White", topSpeed: 60 }} decorative />
        <Drawing vehicle={{ category: "SCOOTER", colour: "Yellow", topSpeed: 60 }} decorative />
      </div>
      {sent ? <div className="interest-form" role="status"><h2>Thank you</h2><p>We have your details and will call you soon.</p><button className="button wide" onClick={close}>Keep looking</button></div>
        : <form className="interest-form" onSubmit={send}>
          <h2>Still deciding?</h2>
          <p>Share your details and we will call to help you choose.</p>
          <input name="name" aria-label="Name" placeholder="Name" autoComplete="name" defaultValue={me?.name} maxLength={120} required />
          <div className="flagged"><Flag /><input name="phone" type="tel" aria-label="Phone number" placeholder="Phone number" autoComplete="tel" defaultValue={me?.phone ?? ""} required /></div>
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
        </form>}
    </Modal>
  );
}

const Flag = () => (
  <svg viewBox="0 0 27 18" width="27" height="18" aria-hidden="true"><path fill="#f93" d="M0 0h27v6H0z" /><path fill="#fff" d="M0 6h27v6H0z" /><path fill="#138808" d="M0 12h27v6H0z" /><circle cx="13.5" cy="9" r="2.3" fill="none" stroke="#000080" strokeWidth=".8" /></svg>
);
