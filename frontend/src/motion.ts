import { useLayoutEffect, useRef } from "react";

/** True for people who asked their phone or computer to show less movement. The rules in motion.css follow it too. */
export const still = () => matchMedia("(prefers-reduced-motion: reduce)").matches;

const EASE = "cubic-bezier(.2, .7, .2, 1)";

/**
 * Lets an element rise gently the first time it comes into view. Elements further to the right start a little later.
 * Nothing is hidden beforehand, so the page is complete even if this never runs.
 */
export function useReveal<T extends HTMLElement>() {
  const ref = useRef<T>(null);
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el || still()) return;
    let rise: Animation | undefined;
    const show = (box: DOMRectReadOnly) => {
      rise = el.animate([{ opacity: 0, translate: "0 22px" }, { opacity: 1, translate: "0 0" }],
        { duration: 520, delay: 200 * Math.min(Math.max(box.left / innerWidth, 0), 1), easing: EASE, fill: "backwards" });
    };
    const box = el.getBoundingClientRect();
    if (box.top < innerHeight && box.bottom > 0 && box.left < innerWidth) {
      show(box);
      return () => rise?.cancel();
    }
    const watcher = new IntersectionObserver(([seen]) => {
      if (!seen.isIntersecting) return;
      watcher.disconnect();
      show(seen.boundingClientRect);
    });
    watcher.observe(el);
    return () => { watcher.disconnect(); rise?.cancel(); };
  }, []);
  return ref;
}

/** Fades the page in when its address changes, but not when the store first opens. */
export function usePageFade<T extends HTMLElement>(address: string) {
  const ref = useRef<T>(null);
  const shown = useRef(address);
  useLayoutEffect(() => {
    if (shown.current === address) return;
    shown.current = address;
    if (!still()) ref.current?.animate([{ opacity: 0 }, { opacity: 1 }], { duration: 280, easing: "ease-out" });
  }, [address]);
  return ref;
}
