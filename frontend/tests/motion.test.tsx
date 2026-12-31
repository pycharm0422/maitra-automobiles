import { act, fireEvent, render, screen } from "@testing-library/react";
import { useRef } from "react";
import { Link, MemoryRouter, Route } from "react-router";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { countUp, jumpTo, useDrag, useReveal, useRipples, useSlidingOrder, useSmoothScroll } from "../src/motion";
import { Pages, growFrom } from "../src/Pages";

/** Switches the animations on or off, as the visitor's own setting does. */
const moving = (yes: boolean) => vi.stubGlobal("matchMedia", () => ({ matches: !yes }));
beforeEach(() => moving(true));

it("countUp ends on the exact text", () => {
  vi.useFakeTimers();
  const el = document.body.appendChild(document.createElement("dd"));
  countUp(el, "4.5 kWh");
  vi.advanceTimersByTime(200);
  expect(el.textContent).toMatch(/^\d\.\d kWh$/);
  vi.advanceTimersByTime(1000);
  expect(el.textContent).toBe("4.5 kWh");
  el.textContent = "New";
  countUp(el, "New");
  expect(el.textContent).toBe("New");
});

describe("useReveal", () => {
  /** An element that rises when it is seen. */
  const Box = ({ seen }: { seen: () => void }) => <div ref={useReveal<HTMLDivElement>(seen)}>x</div>;
  it("waits until the element is on the screen", () => {
    let look: (e: object[]) => void = () => {};
    vi.stubGlobal("IntersectionObserver", class { constructor(f: typeof look) { look = f; } observe() {} disconnect() {} });
    const seen = vi.fn();
    render(<Box seen={seen} />);
    look([{ isIntersecting: false }]);
    expect(seen).not.toHaveBeenCalled();
    look([{ isIntersecting: true, boundingClientRect: { left: 0 } }]);
    expect(seen).toHaveBeenCalledTimes(1);
    expect(Element.prototype.animate).toHaveBeenCalled();
  });
  it("does nothing for people who want less movement", () => {
    moving(false);
    const seen = vi.fn();
    render(<Box seen={seen} />);
    expect(seen).not.toHaveBeenCalled();
  });
});

it("useSlidingOrder moves only what changed its place", () => {
  /** A list in the given order. The pretend browser has no layout, so each place is made up. */
  function List({ order }: { order: string }) {
    return <div ref={useSlidingOrder<HTMLDivElement>(order)}>{order.split("").map((id) => <i key={id}>{id}</i>)}</div>;
  }
  vi.spyOn(HTMLElement.prototype, "offsetTop", "get").mockImplementation(function (this: HTMLElement) { return [...this.parentElement!.children].indexOf(this) * 50; });
  const { rerender } = render(<List order="abc" />);
  rerender(<List order="bac" />);
  expect(vi.mocked(Element.prototype.animate).mock.calls.map(([frames]) => (frames as Keyframe[])[0].translate)).toEqual(["0px 50px", "0px -50px"]);
});

it("useDrag scrolls the list, and the end of a drag is not a click", () => {
  const click = vi.fn();
  /** A list that a mouse can drag. */
  function Track() {
    const ref = useRef<HTMLDivElement>(null);
    useDrag(ref);
    return <div ref={ref} data-testid="track"><button onClick={click}>Card</button></div>;
  }
  moving(false);
  render(<Track />);
  const track = screen.getByTestId("track"), card = screen.getByText("Card");
  /** Presses, moves by so many pixels, and lets go. */
  const drag = (by: number) => {
    fireEvent(card, Object.assign(new MouseEvent("pointerdown", { bubbles: true, clientX: 100 }), { pointerType: "mouse" }));
    fireEvent(window, new MouseEvent("pointermove", { clientX: 100 - by }));
    fireEvent(window, new MouseEvent("pointerup"));
    fireEvent.click(card);
  };
  drag(2);
  expect(click).toHaveBeenCalledTimes(1);
  drag(80);
  expect(click).toHaveBeenCalledTimes(1);
  expect(track.scrollLeft).toBe(80);
  fireEvent.click(card);
  expect(click).toHaveBeenCalledTimes(2);
});

it("a press on a button makes a ripple, except on a disabled one", () => {
  /** Two buttons on a page with ripples. */
  function Page() { useRipples(); return <><button className="button">On</button><button className="button" disabled>Off</button></>; }
  render(<Page />);
  fireEvent.pointerDown(screen.getByText("Off"));
  expect(Element.prototype.animate).not.toHaveBeenCalled();
  fireEvent.pointerDown(screen.getByText("On"));
  expect(Element.prototype.animate).toHaveBeenCalledTimes(1);
});

it("jumpTo moves the page at once, with or without the smooth wheel", () => {
  /** A page with the smooth mouse wheel. */
  function Page() { useSmoothScroll(); return null; }
  jumpTo(40);
  expect(window.scrollTo).toHaveBeenLastCalledWith({ top: 40, behavior: "instant" });
  render(<Page />);
  jumpTo(0);
  expect(window.scrollTo).toHaveBeenLastCalledWith({ top: 0, behavior: "instant" });
});

describe("Pages", () => {
  it("opens a new page at the top, and goes back to the old place", async () => {
    vi.stubGlobal("scrollY", 700);
    render(<MemoryRouter><Pages><Route path="/" element={<Link to="/b">Next</Link>} /><Route path="/b" element={<Link to={-1 as never}>Back</Link>} /></Pages></MemoryRouter>);
    fireEvent.click(screen.getByText("Next"));
    fireEvent.click(await screen.findByText("Back"));
    expect(window.scrollTo).toHaveBeenLastCalledWith({ top: 0, behavior: "instant" });
    await screen.findByText("Next");
    expect(window.scrollTo).toHaveBeenLastCalledWith({ top: 700, behavior: "instant" });
  });
  it("blends the pages when the browser can", async () => {
    const start = vi.fn((swap: () => void) => { act(swap); return { ready: Promise.reject(new Error("overtaken")) }; });
    Object.assign(document, { startViewTransition: start });
    render(<MemoryRouter><Pages><Route path="/" element={<Link to="/b">Next</Link>} /><Route path="/b" element="Page B" /></Pages></MemoryRouter>);
    fireEvent.click(screen.getByText("Next"));
    expect(await screen.findByText("Page B")).toBeTruthy();
    expect(start).toHaveBeenCalledTimes(1);
    delete (document as Partial<Document>).startViewTransition;
  });
  it("lets only one picture grow", () => {
    document.body.innerHTML = '<div class="card"><i class="picture"></i></div><div class="card"><i class="picture"></i></div>';
    const [a, b] = document.querySelectorAll<HTMLElement>(".card");
    growFrom(a);
    growFrom(b);
    expect([a, b].map((c) => c.querySelector<HTMLElement>(".picture")!.style.viewTransitionName ?? "")).toEqual(["", "vehicle-picture"]);
    growFrom(null);
  });
});
