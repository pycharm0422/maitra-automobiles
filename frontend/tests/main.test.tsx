import { screen, waitFor } from "@testing-library/react";
import { act } from "react";
import { afterEach, beforeEach, expect, it, vi } from "vitest";
import { asha, boss, config, server } from "./help";

vi.mock("@fontsource-variable/figtree", () => ({}));
let root: { unmount: () => void } | undefined;
vi.mock("react-dom/client", async (original) => {
  const real = await original<typeof import("react-dom/client")>();
  return { ...real, createRoot: (el: Element) => (root = real.createRoot(el)) };
});

/** Opens the whole website at an address, as a browser does. */
async function visit(address: string, answers = {}) {
  server(answers);
  history.replaceState(null, "", address);
  document.body.innerHTML = '<div id="root"></div>';
  vi.resetModules();
  await act(async () => { await import("../src/main"); });
}
beforeEach(() => { document.cookie = "XSRF-TOKEN=token"; });
afterEach(() => act(() => root?.unmount()));

it("has the bar, the vehicles and the footer on the first page", async () => {
  await visit("/", { "GET /config": { ...config, testStore: true, business: { name: "Maitra Automobiles", phone: "+919811111111", email: "hi@example.com", address: "1 MG Road" } } });
  expect(await screen.findByText(/^Test store/)).toBeTruthy();
  expect(await screen.findAllByRole("article")).toHaveLength(2);
  expect(screen.getByRole("navigation", { name: "Policies" }).querySelectorAll("a")).toHaveLength(7);
  expect(screen.getByRole("link", { name: "hi@example.com" }).getAttribute("href")).toBe("mailto:hi@example.com");
});
it.each(["/account", "/cart", "/checkout", "/bookings", "/bookings/MA26-1", "/admin"])("asks a visitor to log in before %s, and remembers it", async (address) => {
  await visit(address);
  await waitFor(() => expect(location.pathname).toBe("/login"));
  expect(JSON.parse(sessionStorage.getItem("after-login")!).next).toBe(address);
});
it("hides the dashboard from customers", async () => {
  await visit("/admin", { "GET /me": asha });
  expect(await screen.findByRole("heading", { name: "Page not found" })).toBeTruthy();
});
it("opens the dashboard for an admin", async () => {
  await visit("/admin/carts", { "GET /me": boss, "GET /admin/carts": [] });
  expect(await screen.findByRole("heading", { name: "Carts" }, { timeout: 5000 })).toBeTruthy();
});
it("says when a page does not exist", async () => {
  await visit("/nonsense");
  expect(await screen.findByRole("heading", { name: "Page not found" })).toBeTruthy();
});
it("sends the old register address to the login page", async () => {
  await visit("/register");
  await waitFor(() => expect(location.pathname).toBe("/login"));
});
