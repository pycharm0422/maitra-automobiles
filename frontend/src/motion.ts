import Lenis from "lenis";
import { useEffect, useLayoutEffect, useRef, type RefObject } from "react";

/** True for people who asked their phone or computer to show less movement. The rules in motion.css follow it too. */
export const still = () => matchMedia("(prefers-reduced-motion: reduce)").matches;

const EASE = "cubic-bezier(.2, .7, .2, 1)";

/** Only a mouse wheel needs smoothing. Phones and touchpads that are touched directly already glide on their own. */
let glide: Lenis | undefined;

/** Smooths the mouse wheel for the page and for everything that scrolls sideways. Windows keep their own scrolling. */
export function useSmoothScroll() {
  useEffect(() => {
    glide = new Lenis({ autoRaf: true, lerp: 0.12, allowNestedScroll: "smooth", prevent: (node) => node instanceof HTMLDialogElement });
    return () => { glide?.destroy(); glide = undefined; };
  }, []);
}

/** Moves the page at once, without gliding there. */
export function jumpTo(y: number) {
  if (glide) glide.scrollTo(y, { immediate: true, force: true });
  window.scrollTo({ top: y, behavior: "instant" });
}

/**
 * Lets an element rise gently the first time it comes into view. Elements further to the right start a little later.
 * Nothing is hidden beforehand, so the page is complete even if this never runs.
 */
export function useReveal<T extends HTMLElement>(shown?: (el: T) => void) {
  const ref = useRef<T>(null);
  useLayoutEffect(() => {
    const el = ref.current;
    if (!el || still()) return;
    let rise: Animation | undefined;
    /** Lets the element rise. Calls shown first, for the page that uses it. */
    const show = (box: DOMRectReadOnly) => {
      shown?.(el);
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

/** Counts the first number in a text up from zero, such as "320 km", and ends on the exact text. */
export function countUp(el: HTMLElement, text: string) {
  const [number] = /\d+(\.\d+)?/.exec(text) ?? [];
  if (!number) return;
  const places = number.split(".")[1]?.length ?? 0;
  const start = performance.now();
  /** Draws one step of the counting, and asks the browser for the next until the time is over. */
  const frame = (now: number) => {
    const done = Math.min((now - start) / 800, 1);
    el.textContent = done === 1 ? text : text.replace(number, (Number(number) * (1 - (1 - done) ** 3)).toFixed(places));
    if (done < 1 && el.isConnected) requestAnimationFrame(frame);
  };
  frame(start);
}

/** When the children of a list change order, each one slides from its old place to its new one. */
export function useSlidingOrder<T extends HTMLElement>(order: string) {
  const ref = useRef<T>(null);
  const places = useRef(new Map<Element, [number, number]>());
  useLayoutEffect(() => {
    const before = places.current;
    places.current = new Map();
    for (const el of ref.current?.children ?? []) {
      const { offsetLeft: x, offsetTop: y } = el as HTMLElement;
      const old = before.get(el);
      if (old && (old[0] !== x || old[1] !== y) && !still()) {
        el.animate([{ translate: `${old[0] - x}px ${old[1] - y}px` }, { translate: "0 0" }], { duration: 420, easing: EASE });
      }
      places.current.set(el, [x, y]);
    }
  }, [order]);
  return ref;
}

/** Lets a mouse drag a sideways list. It glides on after the button is let go, and a drag does not count as a click. */
export function useDrag(ref: RefObject<HTMLElement | null>) {
  useEffect(() => {
    const el = ref.current;
    if (!el) return;
    let from = 0, last = 0, speed = 0, frame = 0, dragged = false;
    /** Moves the list along with the mouse, and remembers how fast it goes. */
    const move = (e: PointerEvent) => {
      const step = last - e.clientX;
      last = e.clientX;
      if (!dragged && Math.abs(from - e.clientX) < 6) return;
      dragged = true;
      el.classList.add("dragging");
      speed = speed * 0.6 + step * 0.4;
      el.scrollLeft += step;
    };
    /** Lets the list slow down by itself after the mouse button is let go. */
    const coast = () => {
      speed *= 0.94;
      el.scrollLeft += speed;
      if (Math.abs(speed) > 0.5) frame = requestAnimationFrame(coast);
      else el.classList.remove("dragging");
    };
    /** Ends the drag. Calls coast when the list was moving. */
    const up = () => {
      removeEventListener("pointermove", move);
      removeEventListener("pointerup", up);
      removeEventListener("pointercancel", up);
      if (dragged && !still()) coast();
      else el.classList.remove("dragging");
    };
    /** Starts a drag when the left mouse button goes down. */
    const down = (e: PointerEvent) => {
      if (e.pointerType !== "mouse" || e.button) return;
      cancelAnimationFrame(frame);
      from = last = e.clientX;
      speed = 0;
      dragged = false;
      addEventListener("pointermove", move);
      addEventListener("pointerup", up);
      addEventListener("pointercancel", up);
    };
    /** Stops the click at the end of a drag, so that it does not open a vehicle. */
    const click = (e: MouseEvent) => { if (dragged) { e.preventDefault(); e.stopPropagation(); dragged = false; } };
    /** Stops the browser from dragging a picture out of the page. */
    const noGhost = (e: DragEvent) => e.preventDefault();
    el.addEventListener("pointerdown", down);
    el.addEventListener("click", click, true);
    el.addEventListener("dragstart", noGhost);
    return () => {
      up();
      cancelAnimationFrame(frame);
      el.removeEventListener("pointerdown", down);
      el.removeEventListener("click", click, true);
      el.removeEventListener("dragstart", noGhost);
    };
  }, [ref]);
}

/** A soft circle spreads from the place where a button is pressed. */
export function useRipples() {
  useEffect(() => {
    /** Draws the circle on the button that was pressed. */
    const press = (e: PointerEvent) => {
      const button = (e.target as Element).closest?.<HTMLElement>(".button:not(:disabled)");
      if (!button || still()) return;
      const box = button.getBoundingClientRect();
      button.style.setProperty("--x", `${e.clientX - box.left}px`);
      button.style.setProperty("--y", `${e.clientY - box.top}px`);
      button.animate([{ opacity: 0.28, scale: 0 }, { opacity: 0, scale: 1 }], { duration: 550, easing: "ease-out", pseudoElement: "::after" });
    };
    addEventListener("pointerdown", press);
    return () => removeEventListener("pointerdown", press);
  }, []);
}
