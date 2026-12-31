import { act, fireEvent, screen, waitFor } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { pay } from "../../src/payment";
import { Refusal, changes, checkout, last, server } from "../help";

describe("the pretend screen", () => {
  it.each([["Pay successfully", true, { paid: true }], ["Make the payment fail", false, { paid: false, reason: "The bank declined the payment (demo)." }]])(
    "%s", async (button, success, outcome) => {
      server({ "POST /bookings/1/pay": checkout, "POST /bookings/1/demo-payment": null });
      let result: Promise<unknown>;
      await act(async () => { result = pay("/bookings/1"); });
      expect(await screen.findByText("₹5,000")).toBeTruthy();
      await act(async () => fireEvent.click(screen.getByRole("button", { name: button })));
      expect(await result!).toEqual(outcome);
      expect(last("POST", "/bookings/1/demo-payment")!.body).toEqual({ success });
      expect(document.querySelector("dialog")).toBeNull();
    });
  it("gives the reason when a payment cannot start", async () => {
    server({ "POST /bookings/1/pay": new Refusal(409, "Already paid.") });
    expect(await pay("/bookings/1")).toEqual({ paid: false, reason: "Already paid." });
  });
});

describe("Razorpay", () => {
  let options: any;
  let failed: (r: object) => void;
  const razorpay = { ...checkout, mode: "razorpay", payMethod: "UPI" };
  beforeEach(() => {
    vi.stubGlobal("Razorpay", class { constructor(o: object) { options = o; } on(_: string, f: typeof failed) { failed = f; } open() {} });
    options = undefined;
  });
  /** Starts a payment without waiting for its end. */
  async function start(answers = {}) {
    server({ "POST /pay/t1/pay": razorpay, "POST /pay/t1/payment": null, "POST /pay/t1/payment-failed": null, ...answers });
    const end = pay("/pay/t1");
    await waitFor(() => expect(options).toBeDefined());
    return { end };
  }
  it("opens with the order and only the chosen way to pay", async () => {
    const { end } = await start();
    expect(options).toMatchObject({ key: "rzp_test_x", order_id: "order_1", amount: 500000, prefill: { name: "Asha", contact: "9876543210", email: "" } });
    expect(options.config.display.blocks.chosen.instruments).toEqual([{ method: "upi" }]);
    await options.handler({ razorpay_payment_id: "pay_1", razorpay_signature: "sig" });
    expect(await end).toEqual({ paid: true });
    expect(last("POST", "/pay/t1/payment")!.body).toEqual({ paymentId: "pay_1", signature: "sig" });
  });
  it("offers every way when the customer decides", async () => {
    await start({ "POST /pay/t1/pay": { ...razorpay, payMethod: "ANY" } });
    expect(options.config).toBeUndefined();
  });
  it("records a failed try, and gives its reason when the window is closed", async () => {
    const { end } = await start();
    failed({ error: { description: "Card declined", metadata: { payment_id: "pay_1" } } });
    options.modal.ondismiss();
    expect(await end).toEqual({ paid: false, reason: "Card declined" });
    expect(last("POST", "/pay/t1/payment-failed")!.body).toEqual({ paymentId: "pay_1", reason: "Card declined" });
  });
  it("says that the window was closed", async () => {
    const { end } = await start();
    options.modal.ondismiss();
    expect(await end).toEqual({ paid: false, reason: "You closed the payment window before paying." });
    expect(changes()).toEqual(["POST /pay/t1/pay"]);
  });
  it.each([["2026-12-31T09:30:00Z", true], [null, false]])("asks the server when the payment could not be reported (%s)", async (paidAt, paid) => {
    const { end } = await start({ "POST /pay/t1/payment": new Refusal(0), "GET /pay/t1": { paidAt } });
    vi.useFakeTimers();
    options.handler({ razorpay_payment_id: "pay_1", razorpay_signature: "sig" });
    await vi.advanceTimersByTimeAsync(11000);
    const outcome = await end as { paid: boolean; reason?: string };
    expect(outcome.paid).toBe(paid);
    if (!paid) expect(outcome.reason).toContain("do not pay again");
  });
  it("loads Razorpay's script once, and says when it is blocked", async () => {
    vi.stubGlobal("Razorpay", undefined);
    server({ "POST /pay/t1/pay": razorpay });
    const end = pay("/pay/t1");
    await waitFor(() => expect(document.head.querySelector("script[src*=razorpay]")).toBeTruthy());
    fireEvent.error(document.head.querySelector("script[src*=razorpay]")!);
    expect(await end).toMatchObject({ paid: false, reason: expect.stringContaining("did not load") });
    expect(document.head.querySelector("script[src*=razorpay]")).toBeNull();
  });
});
