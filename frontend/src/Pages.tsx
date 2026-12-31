import { useEffect, useLayoutEffect, useRef, useState, type ReactNode } from "react";
import { flushSync } from "react-dom";
import { Routes, useLocation, useNavigationType } from "react-router";
import { jumpTo, still } from "./motion";

/** The name that a vehicle's picture shares between a card and its own page, so that one grows into the other. */
const SHARED = "vehicle-picture";

/** Marks the picture in a card that is about to open. */
export function growFrom(card: HTMLElement | null) {
  document.querySelectorAll<HTMLElement>(".card .picture").forEach((p) => { p.style.viewTransitionName = ""; });
  const picture = card?.querySelector<HTMLElement>(".picture");
  if (picture) picture.style.viewTransitionName = SHARED;
}

/**
 * Shows the page for the current address. When the address changes, the browser blends the old page into the new one.
 * A new page starts at the top. Going back returns to the place where the visitor was.
 */
export function Pages({ children }: { children: ReactNode }) {
  const location = useLocation();
  const how = useNavigationType();
  const [shown, setShown] = useState(location);
  const places = useRef(new Map<string, number>());

  useEffect(() => {
    history.scrollRestoration = "manual";
    // The browser itself keeps the place when the page is loaded again.
    const leave = () => { history.scrollRestoration = "auto"; };
    addEventListener("pagehide", leave);
    return () => removeEventListener("pagehide", leave);
  }, []);
  useLayoutEffect(() => {
    if (location === shown) return;
    if (location.pathname === shown.pathname) {
      setShown(location);
      return;
    }
    places.current.set(shown.key, scrollY);
    /** Draws the new page. Calls jumpTo for the top of the page, or for the old place after Back. */
    const swap = () => {
      flushSync(() => setShown(location));
      jumpTo(how === "POP" ? places.current.get(location.key) ?? 0 : 0);
    };
    if (document.startViewTransition && !still() && !document.hidden) {
      // The browser rejects "ready" when another page change overtakes this one. The page itself is still swapped.
      document.startViewTransition(swap).ready.catch(() => {});
    } else {
      queueMicrotask(swap);
    }
  }, [location, shown, how]);

  return <Routes location={shown}>{children}</Routes>;
}
