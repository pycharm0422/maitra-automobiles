import { useEffect, useId, useRef, useState, type MouseEvent } from "react";
import { Link, NavLink, useLocation } from "react-router";
import type { Category } from "./api";
import { KINDS, rupees } from "./format";
import { Logo } from "./Logo";
import { useStore } from "./store";

/** The bar on top of every page. Calls askLogin from the store for "Log in or sign up". */
export function Header() {
  const { me, cart, askLogin } = useStore();
  const { pathname } = useLocation();
  // On the login page itself the link does nothing new, so that page keeps where the visitor was going.
  const logIn = (e: MouseEvent) => {
    if (pathname === "/login" || e.metaKey || e.ctrlKey) return;
    e.preventDefault();
    setOpen(false);
    askLogin(pathname);
  };
  const [open, setOpen] = useState(false);
  useEffect(() => setOpen(false), [pathname]);
  return (
    <header className="top">
      <Link to="/" className="logo" aria-label="Home"><Logo /></Link>
      <button className="burger" aria-expanded={open} aria-controls="menu" onClick={() => setOpen(!open)}>{open ? "Close" : "Menu"}</button>
      <nav id="menu" aria-label="Main" className={open ? "open" : ""}>
        <div>{(Object.keys(KINDS) as Category[]).map((c) => <KindMenu key={c} category={c} />)}</div>
        <div>
          <NavLink to="/pages/contact">Contact</NavLink>
          {me?.admin && <NavLink to="/admin">Admin</NavLink>}
          <NavLink to="/cart">Cart{cart.length > 0 && <b key={cart.length} className="count" aria-label={`${cart.length} in cart`}>{cart.length}</b>}</NavLink>
          {me && <NavLink to="/bookings">My bookings</NavLink>}
          {me ? <NavLink to="/account">My account</NavLink> : me === null && <NavLink to="/login" className="accent" onClick={logIn}>Log in or sign up</NavLink>}
        </div>
      </nav>
    </header>
  );
}

/** "Scooters" or "Bikes" in the bar. It opens a list of the models. */
function KindMenu({ category }: { category: Category }) {
  const { vehicles } = useStore();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  const box = useRef<HTMLDivElement>(null);
  const id = useId();
  const { plural, path } = KINDS[category];
  useEffect(() => setOpen(false), [pathname]);
  useEffect(() => {
    if (!open) return;
    /** Closes the list on Escape or on a press outside it. */
    const close = (e: Event) => { if (e instanceof KeyboardEvent ? e.key === "Escape" : !box.current?.contains(e.target as Node)) setOpen(false); };
    document.addEventListener("pointerdown", close);
    document.addEventListener("keydown", close);
    return () => { document.removeEventListener("pointerdown", close); document.removeEventListener("keydown", close); };
  }, [open]);
  return (
    <div className="kind" ref={box}>
      <button aria-expanded={open} aria-controls={id} onClick={() => setOpen(!open)}>{plural}<svg viewBox="0 0 10 6" width="10" height="6" aria-hidden="true"><path d="M1 1l4 4 4-4" fill="none" stroke="currentColor" strokeWidth="1.6" /></svg></button>
      <div id={id} className="kind-list" hidden={!open}>
        {vehicles?.filter((v) => v.category === category).map((v) => <Link key={v.id} to={`/vehicles/${v.id}`}><span>{v.name}</span><small>{rupees(v.price)}</small></Link>)}
        <Link to={path} className="kind-all">All {plural.toLowerCase()}</Link>
      </div>
    </div>
  );
}
