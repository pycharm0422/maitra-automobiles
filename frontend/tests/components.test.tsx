import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { expect, it } from "vitest";
import { Field, PhoneInput, Plate, Problem, Status, VehiclePicture, Waiting, useTitle } from "../src/components";
import { scene } from "../src/drawings";
import { Logo } from "../src/Logo";
import { Social } from "../src/Social";
import { bike, scooter } from "./help";

/** Sets the title of the tab. */
const Titled = ({ title }: { title: string }) => { useTitle(title); return null; };

it("names the browser tab", () => {
  const { rerender } = render(<Titled title="Cart" />);
  expect(document.title).toBe("Cart | Maitra Automobiles");
  rerender(<Titled title="" />);
  expect(document.title).toBe("Maitra Automobiles");
});
it("shows an error only when there is one", () => {
  const { container, rerender } = render(<Problem>{""}</Problem>);
  expect(container.innerHTML).toBe("");
  rerender(<Problem>Oh no</Problem>);
  expect(screen.getByRole("alert").textContent).toBe("Oh no");
});
it("shows a booking's number and status in words", () => {
  render(<><Plate large>MA26-1</Plate><Status value="PENDING_PAYMENT" /><Waiting /></>);
  expect(screen.getByText("MA26-1").parentElement!.className).toContain("plate-large");
  expect(screen.getByText("Payment pending").className).toContain("status-pending_payment");
  expect(screen.getByRole("status").textContent).toBe("Loading…");
});
it("tidies a mobile number when the visitor leaves the box", async () => {
  render(<Field label="Mobile" hint="Ten digits"><PhoneInput /></Field>);
  const box = screen.getByLabelText<HTMLInputElement>(/Mobile/);
  await userEvent.type(box, "+91 98765 43210");
  await userEvent.tab();
  expect(box.value).toBe("9876543210");
  expect(screen.getByText("Ten digits")).toBeTruthy();
});
it("shows the first photo, the chosen one, or a drawing", () => {
  const { rerender } = render(<VehiclePicture vehicle={scooter} />);
  expect(screen.getByAltText<HTMLImageElement>("Ola S1 X").src).toContain("/api/images/1");
  rerender(<VehiclePicture vehicle={scooter} imageId={2} />);
  expect(screen.getByAltText<HTMLImageElement>("Ola S1 X").src).toContain("/api/images/2");
  for (const [v, name] of [[scooter, "scooter"], [bike, "bike"]] as const) {
    for (const topSpeed of [null, 300]) {
      rerender(<VehiclePicture vehicle={{ ...v, imageIds: [], topSpeed }} />);
      expect(screen.getByRole("img", { name: `Drawing of a ${name}. No photo yet.` })).toBeTruthy();
    }
  }
});
it("chooses a scene that suits the paint", () => expect(["Passion RED", "Silver", "Teal"].map(scene)).toEqual(["garage", "night", "plain"]));
it("opens the business's pages safely in a new tab, with the right picture", () => {
  render(<><Logo /><Social links={[{ name: "Facebook", url: "https://m.facebook.com/x" }, { name: "Fake", url: "https://notfacebook.com/x" }]} /></>);
  const [real, fake] = screen.getAllByRole("link");
  expect(real.getAttribute("rel")).toBe("noopener noreferrer");
  expect(real.querySelector("svg")!.innerHTML).not.toBe(fake.querySelector("svg")!.innerHTML);
  expect(fake.querySelector("circle")).toBeTruthy();
  expect(screen.getByRole("img", { name: /Maitra/ })).toBeTruthy();
});
