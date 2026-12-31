import { act, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { QrCode } from "../../src/admin/requests/QrCode";
import { RequestPanel } from "../../src/admin/requests/RequestPanel";
import { Requests } from "../../src/admin/requests/Requests";
import { linkProblem, qrLink } from "../../src/admin/requests/link";
import type { PaymentRequest } from "../../src/admin/requests/types";
import { pay } from "../../src/payment";
import { Refusal, bike, changes, last, scooter, server, show } from "../help";

vi.mock("../../src/payment", () => ({ pay: vi.fn() }));
const request: PaymentRequest = {
  number: "MA26-1001", status: "PENDING_PAYMENT", customerName: "Ravi", phone: "9811111111", email: "ravi@example.com", vehicle: "Ola S1 X", amount: 5000, balance: 100000,
  payMethod: "UPI", payToken: "qr", createdAt: "2026-12-31T09:28:00Z", holdExpiresAt: "2027-01-01T09:28:00Z", paidAt: null,
};
const paid: PaymentRequest = { ...request, status: "CONFIRMED", paidAt: "2026-12-31T09:30:00Z" };
const url = "/admin/requests/MA26-1001";
const tab = { opener: {}, location: { replace: vi.fn() }, close: vi.fn() };
beforeEach(() => { tab.location.replace.mockReset(); tab.close.mockReset(); vi.stubGlobal("open", vi.fn(() => tab)); });

/** Opens one request in the dashboard. */
const open = (answers = {}, isNew = false, start = request) => {
  server({ [`GET ${url}`]: request, [`POST ${url}/send`]: { openToSend: null }, ...answers });
  return show(<RequestPanel start={start} isNew={isNew} close={() => {}} />);
};

describe("Requests", () => {
  it("makes a request with the vehicle's deposit, and emails it once", async () => {
    server({ "GET /vehicles": [scooter, { ...bike, stock: 0 }], "GET /admin/requests": [], "POST /admin/requests": request, [`POST ${url}/send`]: { openToSend: null } });
    const { user } = show(<Requests />);
    await screen.findByRole("option", { name: "Ola S1 X, 3 in stock" });
    expect(screen.getByRole<HTMLOptionElement>("option", { name: "Ola Roadster X, sold out" }).disabled).toBe(true);
    await user.type(screen.getByLabelText("Customer's name"), "Ravi");
    await user.type(screen.getByLabelText("Mobile number"), "+91 98111 11111");
    await user.selectOptions(screen.getByLabelText("Vehicle"), "22");
    expect(screen.getByLabelText<HTMLInputElement>(/Amount to pay now/).value).toBe("5000");
    await user.click(screen.getByLabelText("Card"));
    await user.click(screen.getByRole("button", { name: "Create payment request" }));
    expect(await screen.findByText("Emailed to ravi@example.com. The link works for 10 minutes.")).toBeTruthy();
    expect(last("POST", "/admin/requests")!.body).toEqual({ name: "Ravi", phone: "9811111111", email: "", payMethod: "CARD", vehicleId: 22, amount: 5000 });
    expect(changes()).toEqual(["POST /admin/requests", `POST ${url}/send`]);
  });
  it("opens an earlier request without sending it again, and goes back", async () => {
    server({ "GET /admin/requests": [request] });
    const { user } = show(<Requests />);
    await user.click(await screen.findByRole("button", { name: "Open MA26-1001" }));
    expect(screen.getByRole("heading", { name: "₹5,000 to pay by Ravi" })).toBeTruthy();
    expect(changes()).toEqual([]);
    await user.click(screen.getByRole("button", { name: "Back to payment requests" }));
    expect(await screen.findByRole("button", { name: "Open MA26-1001" })).toBeTruthy();
  });
  it("does not ask for more than the price", async () => {
    server({ "GET /admin/requests": [] });
    const { user } = show(<Requests />);
    await screen.findByRole("option", { name: "Ola S1 X, 3 in stock" });
    await user.type(screen.getByLabelText("Customer's name"), "Ravi");
    await user.type(screen.getByLabelText("Mobile number"), "9811111111");
    await user.selectOptions(screen.getByLabelText("Vehicle"), "22");
    await user.clear(screen.getByLabelText(/Amount to pay now/));
    await user.type(screen.getByLabelText(/Amount to pay now/), "105001");
    await user.click(screen.getByRole("button", { name: "Create payment request" }));
    expect(changes()).toEqual([]);
  });
});

describe("RequestPanel", () => {
  it("opens WhatsApp with the message, without giving that page a way back", async () => {
    const { user } = open({ [`POST ${url}/send`]: { openToSend: "https://wa.me/919811111111?text=x" } });
    await user.click(screen.getByRole("button", { name: "Send on WhatsApp" }));
    expect(await screen.findByText(/Press Send in WhatsApp/)).toBeTruthy();
    expect(tab.location.replace).toHaveBeenCalledWith("https://wa.me/919811111111?text=x");
    expect(tab.opener).toBeNull();
  });
  it("says when the browser blocks the tab, and closes it when sending fails", async () => {
    const { user } = open({ [`POST ${url}/send`]: { openToSend: "https://wa.me/1" } });
    vi.mocked(window.open).mockReturnValueOnce(null);
    await user.click(screen.getByRole("button", { name: "Send on WhatsApp" }));
    expect((await screen.findByRole("alert")).textContent).toContain("blocked the WhatsApp tab");
    server({ [`POST ${url}/send`]: new Refusal(409, "Already paid.") });
    await user.click(screen.getByRole("button", { name: "Send on WhatsApp" }));
    await waitFor(() => expect(screen.getByRole("alert").textContent).toBe("Already paid."));
    expect(tab.close).toHaveBeenCalled();
  });
  it("offers no email when the customer gave none", () => {
    open({}, true, { ...request, email: null });
    expect(screen.queryByRole("button", { name: "Send by email" })).toBeNull();
    expect(changes()).toEqual([]);
  });
  it("notices a payment on the customer's own phone", async () => {
    vi.useFakeTimers();
    open({ [`GET ${url}`]: paid });
    await act(() => vi.advanceTimersByTimeAsync(4100));
    expect(screen.getByRole("heading", { name: "₹5,000 received" })).toBeTruthy();
    expect(screen.queryByRole("img", { name: /QR code/ })).toBeNull();
  });
  it("takes the payment on this screen, or shows why it failed", async () => {
    vi.mocked(pay).mockResolvedValueOnce({ paid: false, reason: "Declined" });
    const { user } = open();
    await user.click(screen.getByRole("button", { name: "Take the payment on this screen" }));
    expect((await screen.findByRole("alert")).textContent).toBe("Declined");
    expect(pay).toHaveBeenCalledWith("/pay/qr");
    vi.mocked(pay).mockResolvedValueOnce({ paid: true });
    server({ [`GET ${url}`]: paid });
    await user.click(screen.getByRole("button", { name: "Take the payment on this screen" }));
    expect(await screen.findByRole("heading", { name: "₹5,000 received" })).toBeTruthy();
  });
  it("cancels only after a yes", async () => {
    const { user } = open({ [`DELETE ${url}`]: { ...request, status: "CANCELLED" } });
    vi.mocked(confirm).mockReturnValueOnce(false);
    await user.click(screen.getByRole("button", { name: "Cancel this request" }));
    expect(changes()).toEqual([]);
    await user.click(screen.getByRole("button", { name: "Cancel this request" }));
    expect(await screen.findByText("Cancelled")).toBeTruthy();
    expect(screen.queryByRole("button", { name: /Send/ })).toBeNull();
  });
});

it("the QR code holds the link of the payment page, with one square for each dark dot", () => {
  show(<QrCode text={qrLink(request)} label="Code" />);
  expect(qrLink(request)).toBe(`${window.location.origin}/pay/qr`);
  const [, dots] = screen.getByRole("img", { name: "Code" }).querySelectorAll("path");
  expect(dots.getAttribute("d")!.match(/M/g)!.length).toBeGreaterThan(200);
});
it("warns when a customer's phone cannot open the links", () => {
  expect(linkProblem("localhost")).toContain("only on this computer");
  expect(linkProblem("x-8081.app.github.dev")).toContain("Public");
  expect(linkProblem("maitraautomobiles.in")).toBe("");
});
