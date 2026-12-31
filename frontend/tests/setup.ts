import { cleanup } from "@testing-library/react";
import { afterEach, beforeEach, vi } from "vitest";
import { calls, server } from "./help";

/** What the pretend browser lacks. People who asked for less movement get no animations, so most tests use that setting. */
beforeEach(() => {
  vi.stubGlobal("matchMedia", () => ({ matches: true }));
  vi.stubGlobal("scrollTo", vi.fn());
  vi.stubGlobal("confirm", vi.fn(() => true));
  vi.stubGlobal("IntersectionObserver", class { observe() {} disconnect() {} });
  vi.stubGlobal("ResizeObserver", class { observe() {} disconnect() {} });
  HTMLDialogElement.prototype.showModal = function () { this.open = true; };
  Element.prototype.animate = vi.fn(() => ({ cancel() {} }) as unknown as Animation);
  Element.prototype.scrollBy = vi.fn();
  document.cookie = "XSRF-TOKEN=token";
  sessionStorage.clear();
  calls.length = 0;
  server({});
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  vi.unstubAllGlobals();
  document.body.innerHTML = "";
});
