import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { pay } from "../../src/payment";
import { BookingPage, Bookings } from "../../src/pages/Bookings";
import { Cart, Summary } from "../../src/pages/Cart";
import { CheckoutPage } from "../../src/pages/Checkout";
import { PayPlanChoice } from "../../src/PayPlan";
import { PayPage } from "../../src/pages/Pay";
import { PayLinkPage } from "../../src/pages/PayLink";
import { useStore } from "../../src/store";
import { Refusal, asha, bike, booking, calls, changes, config, here, last, paidBooking, scooter, server, show, store } from "../help";

vi.mock("../../src/payment", () => ({ pay: vi.fn() }));
beforeEach(() => { vi.mocked(pay).mockReset().mockResolvedValue({ paid: true }); });

/** Waits until the store has the cart, as the real pages do behind the login. */
const InStore = ({ children }: { children: React.ReactNode }) => (useStore().me && useStore().config ? children : null);

describe("Cart", () => {
  it("adds up the prices and removes a vehicle", async () => {
    server({ "GET /me": asha, "GET /cart": [scooter, bike], "DELETE /cart/22": [bike] });
    const { user } = show(<Cart />);
    await user.click(await screen.findByRole("button", { name: "Remove Ola S1 X" }));
    await waitFor(() => expect(store.cart).toHaveLength(1));
    expect(within(document.querySelector("aside")!).getByText("₹1,49,999")).toBeTruthy();
    expect(screen.getByRole("link", { name: "Continue to booking" })).toBeTruthy();
  });
  it("stops a booking with a sold-out vehicle", async () => {
    server({ "GET /me": asha, "GET /cart": [{ ...scooter, stock: 0 }], "DELETE /cart/22": new Refusal(500) });
    const { user } = show(<Cart />);
    expect(await screen.findByText("Remove the unavailable vehicle to continue.")).toBeTruthy();
    expect(screen.queryByRole("link", { name: "Continue to booking" })).toBeNull();
    await user.click(screen.getByRole("button", { name: "Remove Ola S1 X" }));
    expect((await screen.findByRole("alert")).textContent).toContain("Something went wrong");
  });
  it("says when it is empty", () => {
    show(<Cart />);
    expect(screen.getByRole("heading", { name: "Your cart is empty" })).toBeTruthy();
  });
  it("Summary says what is paid", () => {
    show(<Summary paid items={[scooter, bike]} />);
    expect(screen.getByText("Deposit paid").nextSibling!.textContent).toBe("₹10,000");
    expect(screen.getByText("Balance, paid to us directly").nextSibling!.textContent).toBe("₹2,49,999");
  });
  it("Summary knows a full payment", () => {
    const items = [{ price: 105000, deposit: 105000 }];
    const { rerender } = render(<Summary items={items} />);
    expect(screen.getByText("Pay now, in full").nextSibling!.textContent).toBe("₹1,05,000");
    rerender(<Summary paid items={items} />);
    expect(screen.getByText("Paid in full").nextSibling!.textContent).toBe("₹1,05,000");
    expect(screen.getByText("Balance, paid to us directly").nextSibling!.textContent).toBe("₹0");
  });
});

describe("CheckoutPage", () => {
  const open = (more = {}) => {
    server({ "GET /me": asha, "GET /cart": [scooter], "POST /bookings?plan=DEPOSIT": booking, "POST /bookings?plan=FULL": booking, ...more });
    return show(<InStore><CheckoutPage /></InStore>, { at: "/checkout", path: "/checkout" });
  };
  it("sends the address and goes on to pay", async () => {
    const { user } = open();
    await user.type(await screen.findByLabelText("Address"), "1 MG Road");
    await user.type(screen.getByLabelText("City"), "Pune");
    await user.type(screen.getByLabelText("State"), "Maharashtra");
    await user.type(screen.getByLabelText("PIN code"), "411001");
    await user.click(screen.getByRole("button", { name: "Pay ₹5,000 deposit" }));
    await waitFor(() => expect(here).toMatchObject({ pathname: "/bookings/MA26-1001", state: { pay: true } }));
    expect(last("POST", "/bookings?plan=DEPOSIT")!.body).toEqual({ name: "Asha", phone: "9876543210", atStore: false, address: "1 MG Road", city: "Pune", state: "Maharashtra", pincode: "411001" });
  });
  it("does not send an incomplete address", async () => {
    const { user } = open();
    await user.click(await screen.findByRole("button", { name: /Pay/ }));
    expect(changes()).toEqual([]);
  });
  it("needs no address when the customer collects at the store", async () => {
    const { user } = open({ "GET /config": { ...config, business: { ...config.business, address: "Shop 4" } } });
    await user.click(await screen.findByLabelText(/At store/));
    expect(screen.getByText(/I will collect it at the store, Shop 4/)).toBeTruthy();
    await user.click(screen.getByRole("button", { name: /Pay/ }));
    await waitFor(() => expect(last("POST", "/bookings?plan=DEPOSIT")!.body).toEqual({ name: "Asha", phone: "9876543210", atStore: true }));
  });
  it("shows why a booking could not be made, and can try again", async () => {
    const { user } = open({ "POST /bookings?plan=DEPOSIT": new Refusal(409, "Just booked by someone else.") });
    await user.click(await screen.findByLabelText(/At store/));
    await user.click(screen.getByRole("button", { name: /Pay/ }));
    expect((await screen.findByRole("alert")).textContent).toContain("Just booked");
    expect(screen.getByRole<HTMLButtonElement>("button", { name: /Pay/ }).disabled).toBe(false);
  });
  it("lets the customer pay the full price", async () => {
    const { user } = open();
    await user.click(await screen.findByLabelText(/At store/));
    expect(screen.getByRole<HTMLInputElement>("radio", { name: /Deposit, ₹5,000/ }).checked).toBe(true);
    await user.click(screen.getByRole("radio", { name: /Full payment, ₹1,05,000/ }));
    expect(screen.getByText(/UPI takes up to ₹1,00,000/)).toBeTruthy();
    expect(screen.getByText("Pay now, in full").nextSibling!.textContent).toBe("₹1,05,000");
    await user.click(screen.getByRole("button", { name: "Pay ₹1,05,000 in full" }));
    await waitFor(() => expect(last("POST", "/bookings?plan=FULL")!.body).toEqual({ name: "Asha", phone: "9876543210", atStore: true }));
  });
  it("offers no choice when the deposit is the full price, and no UPI note for a small price", async () => {
    open({ "GET /cart": [{ ...scooter, price: 5000 }] });
    await screen.findByLabelText(/At store/);
    expect(screen.queryByRole("radio")).toBeNull();
    show(<PayPlanChoice price={90000} deposit={5000} plan="DEPOSIT" choose={() => {}} />);
    expect(screen.queryByText(/UPI/)).toBeNull();
  });
  it("goes back to an empty cart", async () => {
    open({ "GET /cart": [] });
    await waitFor(() => expect(here.pathname).toBe("/cart"));
  });
});

describe("Bookings", () => {
  it("opens the vehicle from a booking, and the booking from its number", async () => {
    server({ "GET /bookings": [booking, { ...paidBooking, number: "MA26-1002", depositTotal: 105000 }] });
    show(<Bookings />, { at: "/bookings", path: "/bookings" });
    const [first, second] = await screen.findAllByRole("listitem");
    expect(within(first).getByText("View and pay").getAttribute("href")).toBe("/bookings/MA26-1001");
    expect(within(second).getByText("View booking")).toBeTruthy();
    expect(first.textContent).toContain("deposit ₹5,000");
    expect(second.textContent).toContain("full payment ₹1,05,000");
    expect(first.className).toBe("whole");
    fireEvent.click(within(first).getByRole("link", { name: "Ola S1 X" }));
    expect(here).toMatchObject({ pathname: "/vehicles/22", state: { booked: true } });
  });
  it("says when there are none, or why they are missing", async () => {
    server({ "GET /bookings": [] });
    show(<Bookings />);
    expect(await screen.findByRole("heading", { name: "No bookings yet" })).toBeTruthy();
    server({ "GET /bookings": new Refusal(500) });
    show(<Bookings />);
    expect(await screen.findByRole("alert")).toBeTruthy();
  });
});

describe("BookingPage", () => {
  const open = (state?: object) => show(<InStore><BookingPage /></InStore>, { at: { pathname: "/bookings/MA26-1001", state }, path: "/bookings/:number" });
  it("pays at once after the checkout, but only once", async () => {
    let paid = false;
    vi.mocked(pay).mockImplementation(async () => { paid = true; return { paid: true }; });
    server({ "GET /me": asha, "GET /bookings/MA26-1001": () => (paid ? paidBooking : booking) });
    open({ pay: true });
    expect(await screen.findByRole("heading", { name: "Booking confirmed" })).toBeTruthy();
    expect(screen.getByText(/emailed the details to asha@example.com/)).toBeTruthy();
    expect(pay).toHaveBeenCalledExactlyOnceWith("/bookings/MA26-1001");
    expect(here.state).toBeNull();
    expect(calls.filter((c) => c.path === "/cart").length).toBeGreaterThan(1);
  });
  it("explains a failed payment and offers another try", async () => {
    vi.mocked(pay).mockResolvedValue({ paid: false, reason: "The bank declined." });
    server({ "GET /me": asha, "GET /bookings/MA26-1001": booking });
    const { user } = open();
    await user.click(await screen.findByRole("button", { name: "Pay ₹5,000 deposit" }));
    expect((await screen.findByRole("alert")).textContent).toContain("The bank declined.");
    expect(await screen.findByRole("button", { name: "Try payment again" })).toBeTruthy();
  });
  it("offers the deposit after a full payment failed, while the vehicle is in the cart", async () => {
    vi.mocked(pay).mockResolvedValue({ paid: false, reason: "Over the limit." });
    const full = { ...booking, depositTotal: 105000, items: [{ ...booking.items[0], deposit: 105000 }] };
    server({ "GET /me": asha, "GET /cart": [scooter], "GET /bookings/MA26-1001": full });
    const { user } = open();
    await user.click(await screen.findByRole("button", { name: "Pay ₹1,05,000 in full" }));
    expect((await screen.findByRole("link", { name: "pay only the deposit" })).getAttribute("href")).toBe("/checkout");
  });
  it("speaks of no balance after a full payment", async () => {
    let paid = false;
    vi.mocked(pay).mockImplementation(async () => { paid = true; return { paid: true }; });
    const full = { depositTotal: 105000, items: [{ ...booking.items[0], deposit: 105000 }] };
    server({ "GET /me": asha, "GET /bookings/MA26-1001": () => ({ ...(paid ? paidBooking : booking), ...full }) });
    open({ pay: true });
    expect((await screen.findByText(/We received your full payment of ₹1,05,000/)).textContent).toMatch(/call you on 9876543210 about delivery/);
  });
  it("shows a paid booking without a button to pay", async () => {
    server({ "GET /me": asha, "GET /bookings/MA26-1001": { ...paidBooking, atStore: true } });
    open();
    expect(await screen.findByText("Paid on 31 Dec 2026.")).toBeTruthy();
    expect(screen.getByText(/Collecting at the store/)).toBeTruthy();
    expect(screen.queryByRole("button")).toBeNull();
  });
  it("offers no payment for a booking that was cancelled before it was paid", async () => {
    server({ "GET /me": asha, "GET /bookings/MA26-1001": { ...booking, status: "CANCELLED" } });
    open();
    expect(await screen.findByText("Cancelled")).toBeTruthy();
    expect(screen.queryByRole("button", { name: /Pay/ })).toBeNull();
  });
  it("hides someone else's booking", async () => {
    server({ "GET /me": asha, "GET /bookings/MA26-1001": new Refusal(404, "This booking was not found.") });
    open();
    expect(await screen.findByRole("heading", { name: "Booking not found" })).toBeTruthy();
  });
});

describe("PayPage", () => {
  const view = { ...booking, payMethod: "UPI" };
  const open = () => show(<PayPage />, { at: "/pay/t1", path: "/pay/:token" });
  it("takes the payment without a login", async () => {
    let paidAt: string | null = null;
    vi.mocked(pay).mockImplementation(async () => { paidAt = "2026-12-31T09:30:00Z"; return { paid: true }; });
    server({ "GET /pay/t1": () => ({ ...view, paidAt }) });
    const { user } = open();
    await user.click(await screen.findByRole("button", { name: "Pay ₹5,000 by UPI" }));
    expect(await screen.findByRole("heading", { name: "Booking confirmed" })).toBeTruthy();
    expect(pay).toHaveBeenCalledWith("/pay/t1");
    expect(screen.queryByRole("button")).toBeNull();
  });
  it("shows why a payment failed", async () => {
    vi.mocked(pay).mockResolvedValue({ paid: false, reason: "No money" });
    server({ "GET /pay/t1": view });
    const { user } = open();
    await user.click(await screen.findByRole("button", { name: /Pay/ }));
    expect((await screen.findByRole("alert")).textContent).toContain("No money");
  });
  it("closes a cancelled or unknown request", async () => {
    server({ "GET /pay/t1": { ...view, status: "CANCELLED" } });
    open();
    expect(await screen.findByRole("heading", { name: "This booking is closed" })).toBeTruthy();
    server({ "GET /pay/t1": new Refusal(404, "x") });
    open();
    expect(await screen.findByRole("heading", { name: "Payment page not found" })).toBeTruthy();
  });
});

describe("PayLinkPage", () => {
  const link = { number: "MA26-1001", customerName: "Ravi" };
  const open = () => show(<PayLinkPage />, { at: "/pay-link/t1?otp=123456&via=whatsapp", path: "/pay-link/:token" });
  it("signs a visitor in with the code and opens the booking", async () => {
    server({ "POST /pay-link/t1/login": link });
    open();
    await waitFor(() => expect(here.pathname).toBe("/bookings/MA26-1001"));
    expect(calls.filter((c) => c.method === "POST")).toMatchObject([{ body: { otp: "123456", via: "WHATSAPP" } }]);
  });
  it("does not use up the code of someone who already owns the booking", async () => {
    server({ "GET /me": asha, "GET /pay-link/t1": link, "GET /bookings/MA26-1001": booking });
    open();
    await waitFor(() => expect(here.pathname).toBe("/bookings/MA26-1001"));
    expect(changes()).toEqual([]);
  });
  it("asks before it logs somebody else out", async () => {
    server({ "GET /me": asha, "GET /pay-link/t1": link, "GET /bookings/MA26-1001": new Refusal(404), "POST /pay-link/t1/login": link });
    const { user } = open();
    expect(await screen.findByText(/You are logged in as Asha/)).toBeTruthy();
    expect(changes()).toEqual([]);
    await user.click(screen.getByRole("button", { name: "Continue as Ravi" }));
    await waitFor(() => expect(here.pathname).toBe("/bookings/MA26-1001"));
  });
  it("explains a link that is too old", async () => {
    server({ "POST /pay-link/t1/login": new Refusal(400, "This code has expired.") });
    open();
    expect((await screen.findByRole("alert")).textContent).toBe("This code has expired.");
    expect(screen.getByRole("link", { name: "Log in" })).toBeTruthy();
  });
});
