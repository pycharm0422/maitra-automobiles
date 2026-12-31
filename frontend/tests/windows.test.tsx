import { act, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import { EnquiryDialog } from "../src/EnquiryDialog";
import { InterestPopup, interestPopup } from "../src/InterestPopup";
import { Modal } from "../src/Modal";
import { News } from "../src/News";
import { useStore } from "../src/store";
import { Refusal, asha, go, last, scooter, server, show, store } from "./help";

describe("Modal", () => {
  it("closes by the cross, by Escape and by a press outside, but not by one inside", () => {
    const close = vi.fn();
    render(<Modal label="Test" close={close}><p>Inside</p></Modal>);
    const dialog = screen.getByRole("dialog", { name: "Test" });
    fireEvent.mouseDown(screen.getByText("Inside"));
    expect(close).not.toHaveBeenCalled();
    fireEvent.mouseDown(dialog);
    fireEvent(dialog, new Event("cancel", { cancelable: true }));
    fireEvent.click(screen.getByRole("button", { name: "Close" }));
    expect(close).toHaveBeenCalledTimes(3);
  });
  it("fades out first, and closes once however often it is pressed", () => {
    vi.useFakeTimers();
    vi.stubGlobal("matchMedia", () => ({ matches: false }));
    const close = vi.fn();
    render(<Modal label="Test" close={close}>x</Modal>);
    for (let i = 0; i < 3; i++) fireEvent.click(screen.getByRole("button", { name: "Close" }));
    expect(close).not.toHaveBeenCalled();
    vi.advanceTimersByTime(1000);
    expect(close).toHaveBeenCalledTimes(1);
  });
});

it("News shows a message for four seconds", async () => {
  show(<News />);
  await waitFor(() => expect(store.me).toBeNull());
  vi.useFakeTimers();
  act(() => store.announce("Thank you!"));
  expect(screen.getByRole("status").textContent).toContain("Thank you!");
  act(() => vi.advanceTimersByTime(3900));
  expect(screen.getByRole("status").textContent).toContain("Thank you!");
  act(() => vi.advanceTimersByTime(200));
  expect(screen.getByRole("status").textContent).toBe("");
});

describe("EnquiryDialog", () => {
  it("starts with what we know, sends the question and says thank you", async () => {
    server({ "GET /me": asha, "POST /enquiries": null });
    const close = vi.fn();
    show(<Later><EnquiryDialog vehicle={scooter} close={close} /></Later>);
    fireEvent.change(await screen.findByLabelText("Your question"), { target: { value: "Colours?" } });
    fireEvent.click(screen.getByRole("button", { name: "Send enquiry" }));
    await waitFor(() => expect(close).toHaveBeenCalled());
    expect(last("POST", "/enquiries")!.body).toEqual({ name: "Asha", phone: "9876543210", email: "asha@example.com", message: "Colours?", vehicleId: 22 });
    expect(store.news).toBe("Thank you, Asha! We have your enquiry about the S1 X and will call you soon.");
  });
  it("stays open with the reason when the server refuses", async () => {
    server({ "GET /me": { ...asha, email: null }, "POST /enquiries": new Refusal(429, "You have sent several.") });
    const close = vi.fn();
    show(<Later><EnquiryDialog vehicle={scooter} close={close} /></Later>);
    fireEvent.change(await screen.findByLabelText("Your question"), { target: { value: "Colours?" } });
    fireEvent.click(screen.getByRole("button", { name: "Send enquiry" }));
    expect((await screen.findByRole("alert")).textContent).toBe("You have sent several.");
    expect(last("POST", "/enquiries")!.body.email).toBeNull();
    expect(close).not.toHaveBeenCalled();
  });
});

/** Waits until the store knows the visitor, as every real page does. */
function Later({ children }: { children: React.ReactNode }) {
  return useStore().me ? children : null;
}

describe("InterestPopup", () => {
  /** Opens the store as this person, just after they logged in. */
  async function justLoggedIn(me: object, at = "/") {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    server({ "GET /me": me, "POST /enquiries/interest": null });
    interestPopup.afterLogin();
    const view = show(<InterestPopup />, { at });
    await waitFor(() => expect(store.me).toBeTruthy());
    return view;
  }
  const heading = () => screen.queryByRole("heading", { name: "Still deciding?" });

  it("opens ten seconds after a newcomer logs in, and only once", async () => {
    await justLoggedIn({ ...asha, newcomer: true });
    await act(() => vi.advanceTimersByTimeAsync(9000));
    expect(heading()).toBeNull();
    await act(() => vi.advanceTimersByTimeAsync(1500));
    expect(heading()).toBeTruthy();
    fireEvent.change(screen.getByLabelText("PIN code"), { target: { value: "411001" } });
    fireEvent.change(screen.getByLabelText("Product interested in"), { target: { value: "0" } });
    fireEvent.click(screen.getByRole("button", { name: "I am interested" }));
    await waitFor(() => expect(heading()).toBeNull());
    expect(last("POST", "/enquiries/interest")!.body).toEqual({ name: "Asha", phone: "9876543210", pincode: "411001", vehicleId: null });
    expect(store.news).toContain("Thank you, Asha!");
    expect(interestPopup.due()).toBeNull();
  });
  it("leaves alone someone who has been here before", async () => {
    await justLoggedIn(asha);
    await act(() => vi.advanceTimersByTimeAsync(20000));
    expect(heading()).toBeNull();
  });
  it("waits while someone pays, and until another window closes", async () => {
    await justLoggedIn({ ...asha, newcomer: true }, "/checkout");
    await act(() => vi.advanceTimersByTimeAsync(20000));
    expect(heading()).toBeNull();
    const other = document.body.appendChild(document.createElement("dialog"));
    other.setAttribute("open", "");
    go("/scooters");
    await act(() => vi.advanceTimersByTimeAsync(2000));
    expect(heading()).toBeNull();
    other.remove();
    await act(() => vi.advanceTimersByTimeAsync(3000));
    expect(heading()).toBeTruthy();
  });
});
