import { screen, waitFor } from "@testing-library/react";
import { expect, it } from "vitest";
import { VehicleCard } from "../src/VehicleCard";
import { afterLogin } from "../src/store";
import { Refusal, asha, changes, here, scooter, server, show, store } from "./help";

it("Buy now puts the vehicle in the cart and opens the booking form", async () => {
  server({ "GET /me": asha, "PUT /cart/22": [scooter] });
  const { user } = show(<VehicleCard vehicle={scooter} />);
  await waitFor(() => expect(store.me).toBeTruthy());
  await user.click(screen.getByRole("button", { name: "Buy S1 X now" }));
  await waitFor(() => expect(here.pathname).toBe("/checkout"));
  expect(store.cart).toHaveLength(1);
});
it("Buy now asks a visitor to log in first, and remembers the vehicle", async () => {
  const { user } = show(<VehicleCard vehicle={scooter} />);
  await waitFor(() => expect(store.me).toBeNull());
  await user.click(screen.getByRole("button", { name: "Buy S1 X now" }));
  await waitFor(() => expect(store.askingLogin).toBe(true));
  expect(afterLogin.take()).toEqual({ next: "/checkout", vehicleId: 22 });
  expect(changes()).toEqual([]);
});
it("says why a vehicle could not be bought", async () => {
  server({ "GET /me": asha, "PUT /cart/22": new Refusal(409, "This vehicle is not available right now.") });
  const { user } = show(<VehicleCard vehicle={scooter} wide />);
  await waitFor(() => expect(store.me).toBeTruthy());
  await user.click(screen.getByRole("button", { name: "Buy S1 X now" }));
  expect((await screen.findByRole("alert")).textContent).toContain("not available");
  expect(here.pathname).toBe("/");
});
it("offers only Enquire when it is out of stock", async () => {
  const { user } = show(<VehicleCard vehicle={{ ...scooter, stock: 0 }} />);
  expect(screen.getByText("Out of stock")).toBeTruthy();
  expect(screen.queryByRole("button", { name: /Buy/ })).toBeNull();
  await user.click(screen.getByRole("link", { name: /Enquire/ }));
  expect(here.pathname + here.search).toBe("/vehicles/22?enquire");
});
it("Explore opens the vehicle's page, and marks its picture to grow", async () => {
  const { user, container } = show(<VehicleCard vehicle={scooter} />);
  await user.click(screen.getByRole("link", { name: /Explore/ }));
  expect(here.pathname).toBe("/vehicles/22");
  expect(container.querySelector(".picture")).toBeTruthy();
});
