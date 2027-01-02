import { fireEvent, screen, waitFor, within } from "@testing-library/react";
import { describe, expect, it, vi } from "vitest";
import Admin from "../../src/admin/Admin";
import { AdminBookings } from "../../src/admin/AdminBookings";
import { AdminVehicles } from "../../src/admin/AdminVehicles";
import { Carts } from "../../src/admin/Carts";
import { Customers } from "../../src/admin/Customers";
import { Enquiries } from "../../src/admin/Enquiries";
import { Overview } from "../../src/admin/Overview";
import { Payments } from "../../src/admin/Payments";
import { shrink } from "../../src/admin/shrink";
import { Refusal, booking, changes, last, paidBooking, scooter, server, show } from "../help";

const at = "2026-12-31T09:28:00Z";
const totals = { depositsToday: 5000, depositsMonth: 105000, openBookings: 2, needAttention: 0, newEnquiries: 3, peopleWithCarts: 4, failedPaymentsMonth: 1 };
/** The rows of the table, without its heading. */
const rows = async () => (await screen.findAllByRole("row")).slice(1);

describe("Admin", () => {
  it("shows the section in the address, or the overview", async () => {
    server({ "GET /admin/overview": { totals, topVehicles: [], lowStock: [] }, "GET /admin/carts": [] });
    const { unmount } = show(<Admin />, { at: "/admin/carts", path: "/admin/:section?" });
    expect(screen.getByRole("heading", { level: 1 }).textContent).toBe("Carts");
    expect(within(screen.getByRole("navigation", { name: "Admin" })).getAllByRole("link")).toHaveLength(9);
    unmount();
    show(<Admin />, { at: "/admin/nonsense", path: "/admin/:section?" });
    expect(screen.getByRole("heading", { level: 1 }).textContent).toBe("Overview");
  });
});

describe("the read-only tables", () => {
  it("Overview shows the numbers, and what needs attention", async () => {
    server({ "GET /admin/overview": { totals: { ...totals, needAttention: 1 }, topVehicles: [{ vehicleName: "Ola S1 X", bookings: 4 }], lowStock: [{ id: 1, vehicleName: "Ola S1 Z", stock: 0 }, { id: 2, vehicleName: "Ola S1 Y", stock: 1 }] } });
    show(<Overview />);
    expect((await screen.findByText("Paid online this month")).nextSibling!.textContent).toBe("₹1,05,000");
    expect(screen.getByRole("link").textContent).toBe("1 booking needs your attention");
    expect(screen.getAllByRole("listitem").map((l) => l.textContent)).toEqual(["Ola S1 X (4)", "Ola S1 Z (none left)", "Ola S1 Y (1 left)"]);
  });
  it("Carts, Customers and Payments show their rows", async () => {
    server({
      "GET /admin/carts": [{ vehicleId: 1, vehicleName: "Ola S1 X", stock: 2, people: 3, lastAdded: at }, { vehicleId: 2, vehicleName: "Ola S1 Z", stock: 2, people: 0, lastAdded: null }],
      "GET /admin/customers": [{ id: 1, email: "a@example.com", phone: "+919876543210", name: "Asha", role: "ADMIN", bookings: 1, depositsPaid: 5000, createdAt: at, lastLoginAt: at },
        { id: 2, email: null, phone: "+919811111111", name: null, role: "CUSTOMER", bookings: 0, depositsPaid: 0, createdAt: at, lastLoginAt: null }],
      "GET /admin/payments": [{ paymentId: "pay_1", bookingNumber: "MA26-1", customerName: "Asha", status: "SUCCESS", amount: 5000, method: "upi", error: null, createdAt: at },
        { paymentId: "pay_1", bookingNumber: "MA26-1", customerName: "Asha", status: "FAILED", amount: 5000, method: null, error: "Declined", createdAt: at }],
    });
    const text = async () => (await rows()).map((r) => [...r.querySelectorAll("td")].map((c) => c.textContent!.replaceAll("\u202f", " ")).join("|"));
    let view = show(<Carts />);
    expect(await text()).toEqual(["Ola S1 X|3|2|31 Dec, 2:58 pm", "Ola S1 Z|0|2|"]);
    view.unmount();
    view = show(<Customers />);
    expect(await text()).toEqual(["Ashaa@example.com9876543210Admin|1|₹5,000|31 Dec, 2:58 pm|31 Dec, 2:58 pm", "9811111111|0|₹0|31 Dec, 2:58 pm|Not yet"]);
    view.unmount();
    show(<Payments />);
    expect(await text()).toEqual(["31 Dec, 2:58 pm|MA26-1|Asha|₹5,000|Successful|pay_1upi", "31 Dec, 2:58 pm|MA26-1|Asha|₹5,000|FailedDeclined|pay_1"]);
  });
  it.each([["Overview", Overview, "/overview"], ["Carts", Carts, "/carts"], ["Customers", Customers, "/customers"], ["Payments", Payments, "/payments"],
    ["Enquiries", Enquiries, "/enquiries"], ["AdminBookings", AdminBookings, "/bookings"]] as const)("%s says why it is empty", async (_, Part, path) => {
    server({ [`GET /admin${path}`]: new Refusal(500, "The server is unwell.") });
    show(<Part />);
    expect((await screen.findByRole("alert")).textContent).toBe("The server is unwell.");
  });
});

describe("Enquiries", () => {
  const row = { id: 1, kind: "QUESTION", pincode: null, vehicleName: "Ola S1 X", name: "Asha", phone: "9876543210", email: null, message: "Colours?", status: "NEW", createdAt: at };
  it("shows both kinds and saves a new status", async () => {
    server({ "GET /admin/enquiries": [row, { ...row, id: 2, kind: "INTEREST", name: "Ravi", vehicleName: null, pincode: "411001" }], "PUT /admin/enquiries/1/status": null });
    show(<Enquiries />);
    const [question, interest] = await rows();
    expect(within(question).getByRole("link", { name: "9876543210" }).getAttribute("href")).toBe("tel:+919876543210");
    expect(interest.textContent).toContain("Not decidedInterested, asked for a call");
    fireEvent.change(screen.getByLabelText("Status of enquiry from Asha"), { target: { value: "CLOSED" } });
    await waitFor(() => expect(screen.getByLabelText<HTMLSelectElement>("Status of enquiry from Asha").value).toBe("CLOSED"));
    expect(last("PUT", "/admin/enquiries/1/status")!.body).toEqual({ status: "CLOSED" });
  });
  it("keeps the old status when the change fails", async () => {
    server({ "GET /admin/enquiries": [row], "PUT /admin/enquiries/1/status": new Refusal(500, "No.") });
    show(<Enquiries />);
    fireEvent.change(await screen.findByLabelText("Status of enquiry from Asha"), { target: { value: "CLOSED" } });
    expect((await screen.findByRole("alert")).textContent).toBe("No.");
    expect(screen.getByLabelText<HTMLSelectElement>("Status of enquiry from Asha").value).toBe("NEW");
  });
});

describe("AdminBookings", () => {
  const paid = { ...paidBooking, email: "asha@example.com", attention: "Paid twice." };
  const open = (more = {}) => { server({ "GET /admin/bookings": [paid, { ...booking, number: "MA26-1002", email: null, attention: null }], ...more }); return show(<AdminBookings />); };
  it("hides unpaid bookings until they are asked for", async () => {
    const { user } = open();
    expect(await rows()).toHaveLength(1);
    await user.click(screen.getByLabelText("Paid bookings only"));
    expect((await rows())[1].textContent).toContain("Payment pending");
    expect(screen.getByRole("link", { name: "Download CSV" }).getAttribute("href")).toBe("/api/admin/bookings.csv");
  });
  it("moves a booking, but cancels only after a yes", async () => {
    open({ "PUT /admin/bookings/MA26-1001/status": { ...paid, status: "READY" } });
    const status = await screen.findByLabelText<HTMLSelectElement>("Status of MA26-1001");
    vi.mocked(confirm).mockReturnValue(false);
    fireEvent.change(status, { target: { value: "CANCELLED" } });
    expect(changes()).toEqual([]);
    fireEvent.change(status, { target: { value: "READY" } });
    await waitFor(() => expect(status.value).toBe("READY"));
  });
  it("removes a warning, or says why it could not", async () => {
    const { user } = open({ "DELETE /admin/bookings/MA26-1001/attention": new Refusal(500, "No.") });
    await user.click(await screen.findByRole("button", { name: "Mark as handled" }));
    expect((await screen.findByText("No."))).toBeTruthy();
    server({ "DELETE /admin/bookings/MA26-1001/attention": { ...paid, attention: null } });
    await user.click(screen.getByRole("button", { name: "Mark as handled" }));
    await waitFor(() => expect(screen.queryByText(/Paid twice/)).toBeNull());
  });
});

describe("AdminVehicles", () => {
  it("adds a vehicle, and stays on it for the photos", async () => {
    server({ "GET /vehicles": [], "POST /admin/vehicles": { ...scooter, imageIds: [] } });
    const { user } = show(<AdminVehicles />);
    await user.click(await screen.findByRole("button", { name: "Add a vehicle" }));
    expect(screen.getByText("Add the vehicle first, then its photos.")).toBeTruthy();
    await user.type(screen.getByLabelText("Brand"), "Ola");
    await user.type(screen.getByLabelText("Name and model"), "S1 X");
    await user.type(screen.getByLabelText(/Full price/), "105000");
    await user.type(screen.getByLabelText(/Booking deposit/), "5000");
    await user.click(screen.getByRole("button", { name: "Add vehicle" }));
    expect(await screen.findByText("Saved.")).toBeTruthy();
    expect(last("POST", "/admin/vehicles")!.body).toMatchObject({ brand: "Ola", name: "S1 X", category: "SCOOTER", price: 105000, deposit: 5000, stock: 1, kmDriven: 0, rangeKm: null, batteryKwh: null });
    expect(screen.getByLabelText("Add photos")).toBeTruthy();
  });
  it("changes a vehicle and keeps the form when the server refuses", async () => {
    server({ "GET /vehicles": [scooter], "PUT /admin/vehicles/22": new Refusal(400, "The booking deposit cannot be more than the price.") });
    const { user } = show(<AdminVehicles />);
    await user.click(await screen.findByRole("button", { name: "Edit Ola S1 X" }));
    await user.clear(screen.getByLabelText(/In stock/));
    await user.type(screen.getByLabelText(/In stock/), "9");
    await user.click(screen.getByRole("button", { name: "Save changes" }));
    expect((await screen.findByRole("alert")).textContent).toContain("cannot be more than the price");
    expect(last("PUT", "/admin/vehicles/22")!.body).toMatchObject({ stock: 9, rangeKm: 242, chargeHours: null });
    await user.click(screen.getByRole("button", { name: "Back to all vehicles" }));
    expect(await rows()).toHaveLength(1);
  });
  it("adds and removes photos", async () => {
    vi.stubGlobal("createImageBitmap", async () => ({ width: 4000, height: 2000 }));
    vi.spyOn(HTMLCanvasElement.prototype, "getContext").mockReturnValue({ fillRect() {}, drawImage() {} } as never);
    vi.spyOn(HTMLCanvasElement.prototype, "toBlob").mockImplementation((done) => done(new Blob(["x"])));
    server({ "GET /vehicles": [scooter], "POST /admin/vehicles/22/images": { ...scooter, imageIds: [1, 2, 3] }, "DELETE /admin/vehicles/22/images/1": { ...scooter, imageIds: [2, 3] } });
    const { user } = show(<AdminVehicles />);
    await user.click(await screen.findByRole("button", { name: "Edit Ola S1 X" }));
    await user.upload(screen.getByLabelText("Add photos"), new File(["x"], "a.png", { type: "image/png" }));
    await waitFor(() => expect(screen.getAllByRole("figure")).toHaveLength(3));
    expect(last("POST", "/admin/vehicles/22/images")!.body.get("file").name).toBe("photo.jpg");
    await user.click(screen.getAllByRole("button", { name: "Remove" })[0]);
    await waitFor(() => expect(screen.getAllByRole("figure")).toHaveLength(2));
  });
  it("deletes a vehicle only after a yes", async () => {
    server({ "GET /vehicles": [scooter], "DELETE /admin/vehicles/22": null });
    const { user } = show(<AdminVehicles />);
    vi.mocked(confirm).mockReturnValueOnce(false);
    await user.click(await screen.findByRole("button", { name: "Delete Ola S1 X" }));
    expect(changes()).toEqual([]);
    await user.click(screen.getByRole("button", { name: "Delete Ola S1 X" }));
    expect(await screen.findByText("No vehicles yet. Add the first one.")).toBeTruthy();
  });
});

describe("shrink", () => {
  it("makes a phone's photo at most 1600 pixels, and never larger than it was", async () => {
    vi.spyOn(HTMLCanvasElement.prototype, "getContext").mockReturnValue({ fillRect() {}, drawImage() {} } as never);
    const sizes: number[][] = [];
    vi.spyOn(HTMLCanvasElement.prototype, "toBlob").mockImplementation(function (this: HTMLCanvasElement, done) { sizes.push([this.width, this.height]); done(sizes.length < 3 ? new Blob(["x"]) : null); });
    const file = new File(["x"], "a.png");
    for (const [width, height] of [[3000, 4000], [800, 600], [800, 600]]) {
      vi.stubGlobal("createImageBitmap", async () => ({ width, height }));
      expect((await shrink(file)).name).toBe(sizes.length < 3 ? "photo.jpg" : "a.png");
    }
    expect(sizes).toEqual([[1200, 1600], [800, 600], [800, 600]]);
  });
  it("names a file that is not a photo", async () => {
    vi.stubGlobal("createImageBitmap", async () => { throw new Error("x"); });
    await expect(shrink(new File(["x"], "bill.pdf"))).rejects.toThrow("bill.pdf is not a photo we can read.");
  });
});
