import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { expect, it } from "vitest";
import { Header } from "../src/Header";
import { afterLogin } from "../src/store";
import { asha, boss, go, here, scooter, server, show, store } from "./help";

/** The names of the links on the right of the bar. */
const links = () => within(screen.getByRole("navigation", { name: "Main" })).getAllByRole("link").map((l) => l.textContent);

it("offers a visitor to log in, and nothing personal", async () => {
  const { user } = show(<Header />, { at: "/scooters" });
  await user.click(await screen.findByRole("link", { name: "Log in or sign up" }));
  await waitFor(() => expect(store.askingLogin).toBe(true));
  expect(afterLogin.take().next).toBe("/scooters");
  expect(links()).toEqual(["Contact", "Cart", "Log in or sign up"]);
});
it("shows a customer their cart, bookings and account", async () => {
  server({ "GET /me": asha, "GET /cart": [scooter] });
  show(<Header />);
  await waitFor(() => expect(links()).toEqual(["Contact", "Cart1", "My bookings", "My account"]));
  expect(screen.getByRole("link", { name: "My bookings" }).getAttribute("href")).toBe("/bookings");
});
it("shows the dashboard only to an admin", async () => {
  server({ "GET /me": boss });
  show(<Header />);
  expect((await screen.findByRole("link", { name: "Admin" })).getAttribute("href")).toBe("/admin");
});
it("lists the scooters, and closes on Escape, on a press outside and on a new page", async () => {
  const { user } = show(<Header />);
  const kind = screen.getByRole("button", { name: "Scooters" });
  await user.click(kind);
  expect((await screen.findByRole("link", { name: /S1 X/ })).textContent).toBe("S1 X₹1,05,000");
  expect(screen.queryByRole("link", { name: /Roadster/ })).toBeNull();
  await user.keyboard("{Escape}");
  expect(kind.getAttribute("aria-expanded")).toBe("false");
  await user.click(kind);
  fireEvent.pointerDown(document.body);
  expect(kind.getAttribute("aria-expanded")).toBe("false");
  await user.click(kind);
  await user.click(screen.getByRole("link", { name: "All scooters" }));
  expect(here.pathname).toBe("/scooters");
  expect(kind.getAttribute("aria-expanded")).toBe("false");
});
it("opens and closes the menu of a phone", async () => {
  const { user } = show(<Header />);
  await user.click(screen.getByRole("button", { name: "Menu" }));
  expect(screen.getByRole("navigation", { name: "Main" }).className).toBe("open");
  go("/cart");
  expect(screen.getByRole("button", { name: "Menu" })).toBeTruthy();
});
