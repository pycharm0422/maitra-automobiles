import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { Catalogue } from "../../src/pages/Catalogue";
import { Home } from "../../src/pages/Home";
import { PolicyPage } from "../../src/pages/Policies";
import { VehiclePage } from "../../src/pages/Vehicle";
import { Refusal, asha, bike, changes, config, go, here, scooter, server, show, store } from "../help";

describe("Home", () => {
  it("shows scooters and bikes apart, and the lowest deposit", async () => {
    server({ "GET /vehicles": [scooter, { ...bike, deposit: 3000 }] });
    show(<Home />);
    expect(await screen.findByText(/from ₹3,000/)).toBeTruthy();
    const [, scooters, bikes] = document.querySelectorAll<HTMLElement>("section");
    expect(within(scooters).getAllByRole("article")).toHaveLength(1);
    expect(within(bikes).getByRole("article").textContent).toContain("Roadster X");
  });
  it("slides the scooters, and switches the arrows off at the ends", async () => {
    show(<Home />);
    const more = await screen.findByRole<HTMLButtonElement>("button", { name: "More scooters" });
    const track = document.querySelector<HTMLElement>(".track")!;
    Object.defineProperties(track, { clientWidth: { value: 400 }, scrollWidth: { value: 1000 } });
    fireEvent.click(more);
    expect(track.scrollBy).toHaveBeenCalledWith({ left: 400, behavior: "auto" });
    expect(screen.getByRole<HTMLButtonElement>("button", { name: "Previous scooters" }).disabled).toBe(true);
    track.scrollLeft = 600;
    fireEvent.scroll(track);
    expect(more.disabled).toBe(true);
    expect(screen.getByRole<HTMLButtonElement>("button", { name: "Previous scooters" }).disabled).toBe(false);
  });
  it("can try again when the vehicles did not load", async () => {
    server({ "GET /vehicles": new Refusal(400, "No vehicles.") });
    show(<Home />);
    const again = await screen.findByRole("button", { name: "Try again" });
    server({});
    fireEvent.click(again);
    expect(await screen.findAllByRole("article")).toHaveLength(2);
  });
});

describe("Catalogue", () => {
  const cheap = { ...scooter, id: 23, name: "S1 Z", colour: "Blue", price: 99000, rangeKm: null, topSpeed: null };
  const fast = { ...scooter, id: 24, name: "S1 Pro", colour: "Silver", price: 170000, rangeKm: 320, topSpeed: 130 };
  const names = () => screen.getAllByRole("heading", { level: 3 }).map((h) => h.textContent);

  it("lists only its own kind", async () => {
    show(<Catalogue category="MOTORCYCLE" />);
    await waitFor(() => expect(names()).toEqual(["Ola Roadster X"]));
  });
  it.each([["low", ["S1 Z", "S1 X", "S1 Pro"]], ["high", ["S1 Pro", "S1 X", "S1 Z"]], ["range", ["S1 Pro", "S1 X", "S1 Z"]], ["speed", ["S1 Pro", "S1 X", "S1 Z"]],
    ["featured", ["S1 X", "S1 Z", "S1 Pro"]]])("sorts by %s", async (sort, order) => {
    server({ "GET /vehicles": [scooter, cheap, fast] });
    show(<Catalogue category="SCOOTER" />);
    await screen.findAllByRole("article");
    fireEvent.change(screen.getByLabelText("Sort by"), { target: { value: sort } });
    expect(names()).toEqual(order.map((n) => `Ola ${n}`));
  });
  it("finds every word of a search, in any order, and can clear it", async () => {
    server({ "GET /vehicles": [scooter, cheap, fast] });
    const { user } = show(<Catalogue category="SCOOTER" />);
    await screen.findAllByRole("article");
    await user.type(screen.getByRole("searchbox"), "BLUE  s1");
    expect(names()).toEqual(["Ola S1 Z"]);
    await user.type(screen.getByRole("searchbox"), " petrol");
    await user.click(screen.getByRole("button", { name: "Clear search" }));
    expect(names()).toHaveLength(3);
  });
  it("says when nothing is on sale", async () => {
    server({ "GET /vehicles": [] });
    show(<Catalogue category="MOTORCYCLE" />);
    expect(await screen.findByText("No bikes on sale right now.")).toBeTruthy();
  });
});

type Place = NonNullable<Parameters<typeof show>[1]>["at"];
describe("VehiclePage", () => {
  const open = (at: Place = "/vehicles/22") => show(<VehiclePage />, { at, path: "/vehicles/:id" });

  it("shows the price, the balance and only the details that are known", async () => {
    server({ "GET /vehicles/22": scooter });
    open();
    expect(await screen.findByText(/deposit of ₹5,000 now to book it, and the balance of ₹1,00,000/)).toBeTruthy();
    expect(screen.getByText("242 km")).toBeTruthy();
    expect(screen.queryByText("Full charge")).toBeNull();
    expect(document.title).toBe("Ola S1 X | Maitra Automobiles");
  });
  it("offers Buy now and Enquire, and closes the enquiry again", async () => {
    server({ "GET /vehicles/22": { ...scooter, stock: 1 } });
    const { user } = open();
    expect(await screen.findByText("Only 1 available")).toBeTruthy();
    expect(screen.getByRole("button", { name: /Buy now/ })).toBeTruthy();
    await user.click(screen.getByRole("button", { name: /Enquire/ }));
    expect(screen.getByRole("dialog", { name: "Enquire about Ola S1 X" })).toBeTruthy();
    await user.click(screen.getByRole("button", { name: "Close" }));
    expect(screen.queryByRole("dialog")).toBeNull();
  });
  it("offers Book again from My bookings, also after an enquiry was opened", async () => {
    server({ "GET /me": asha, "GET /vehicles/22": scooter, "PUT /cart/22": [scooter] });
    const { user } = open({ pathname: "/vehicles/22", state: { booked: true } });
    await user.click(await screen.findByRole("button", { name: /Enquire/ }));
    await user.click(screen.getByRole("button", { name: "Close" }));
    await waitFor(() => expect(store.me).toBeTruthy());
    await user.click(screen.getByRole("button", { name: /Book again/ }));
    await waitFor(() => expect(here.pathname).toBe("/checkout"));
    expect(changes()).toEqual(["PUT /cart/22"]);
  });
  it("shows only the details, the text and Enquire when it is out of stock", async () => {
    server({ "GET /vehicles/22": { ...scooter, stock: 0 } });
    open({ pathname: "/vehicles/22", state: { booked: true } });
    expect(await screen.findByText("Out of stock.")).toBeTruthy();
    expect(screen.queryByRole("button", { name: /Book again|Buy now/ })).toBeNull();
    expect(screen.getByRole("button", { name: /Enquire/ })).toBeTruthy();
    expect(screen.queryByText(/available$/)).toBeNull();
  });
  it("changes the large picture", async () => {
    server({ "GET /vehicles/22": scooter });
    const { user } = open();
    await user.click(await screen.findByRole("button", { name: "Photo 2" }));
    expect(screen.getByAltText<HTMLImageElement>("Ola S1 X").src).toContain("/api/images/2");
  });
  it("shows the next vehicle's own picture and price after a picture of the first was chosen", async () => {
    const slow = Promise.withResolvers<object>();
    server({ "GET /vehicles/22": scooter, "GET /vehicles/31": () => slow.promise });
    const { user } = open();
    await user.click(await screen.findByRole("button", { name: "Photo 2" }));
    await waitFor(() => expect(store.vehicles).toHaveLength(2));
    go("/vehicles/31");
    expect.soft(screen.getByRole("heading", { level: 1 }).textContent).toBe("Ola Roadster X");
    slow.resolve(bike);
    expect((await screen.findByAltText<HTMLImageElement>("Ola Roadster X")).src).toContain("/api/images/7");
  });
  it("says when a vehicle is gone", async () => {
    server({ "GET /vehicles/99": new Refusal(404, "This vehicle was not found.") });
    open("/vehicles/99");
    expect(await screen.findByRole("heading", { name: "Vehicle not available" })).toBeTruthy();
  });
});

describe("PolicyPage", () => {
  it.each(["about", "contact", "pricing", "delivery", "refunds", "terms", "privacy"])("has the page %s", (page) => {
    show(<PolicyPage />, { at: `/pages/${page}`, path: "/pages/:page" });
    expect(screen.getByRole("heading", { level: 1 }).textContent).not.toBe("Page not found");
  });
  it("shows the business's details and social pages once they are set", async () => {
    server({ "GET /config": { ...config, business: { name: "M", phone: "+919811111111", email: "hi@example.com", address: "1 MG Road" }, links: [{ name: "Instagram", url: "https://instagram.com/x" }] } });
    show(<PolicyPage />, { at: "/pages/contact", path: "/pages/:page" });
    expect((await screen.findByRole("link", { name: "+919811111111" })).getAttribute("href")).toBe("tel:+919811111111");
    expect(screen.getByRole("link", { name: "Instagram" })).toBeTruthy();
    expect(screen.queryByText(/To confirm/)).toBeNull();
  });
  it("says when a page does not exist", () => {
    show(<PolicyPage />, { at: "/pages/x", path: "/pages/:page" });
    expect(screen.getByText("This page does not exist.")).toBeTruthy();
  });
});
