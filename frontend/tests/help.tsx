import { act, render } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useEffect, type ReactNode } from "react";
import { MemoryRouter, Route, Routes, useLocation, useNavigate, type NavigateOptions, type To } from "react-router";
import { vi } from "vitest";
import type { Booking, Checkout, Config, Me, Vehicle } from "../src/api";
import { StoreProvider, useStore } from "../src/store";

export const scooter: Vehicle = {
  id: 22, name: "S1 X", brand: "Ola", tagline: "", category: "SCOOTER", modelYear: 2026, kmDriven: 0, colour: "Passion red", description: "A light scooter.",
  price: 105000, deposit: 5000, stock: 3, imageIds: [1, 2], rangeKm: 242, topSpeed: 125, batteryKwh: 4, chargeHours: null,
};
export const bike: Vehicle = { ...scooter, id: 31, name: "Roadster X", category: "MOTORCYCLE", colour: "Black", price: 154999, stock: 1, imageIds: [7, 8], rangeKm: 500, topSpeed: 105 };
export const asha: Me = { email: "asha@example.com", phone: "+919876543210", name: "Asha", admin: false, hasPassword: false, newcomer: false };
export const boss: Me = { ...asha, email: "boss@example.com", name: "Boss", admin: true };
export const config: Config = {
  business: { name: "Maitra Automobiles", phone: "", email: "", address: "" }, googleLogin: false, testStore: false, mobileCodes: true,
  loginWays: { email: true, mobile: true }, links: [],
};
export const booking: Booking = {
  number: "MA26-1001", status: "PENDING_PAYMENT", items: [{ vehicleId: 22, vehicleName: "Ola S1 X", price: 105000, deposit: 5000 }], priceTotal: 105000,
  depositTotal: 5000, customerName: "Asha", phone: "9876543210", atStore: false, address: "1 MG Road", city: "Pune", state: "Maharashtra", pincode: "411001",
  createdAt: "2026-12-31T09:28:00Z", paidAt: null, holdExpiresAt: null,
};
export const paidBooking: Booking = { ...booking, status: "CONFIRMED", paidAt: "2026-12-31T09:30:00Z" };
export const checkout: Checkout = {
  mode: "demo", keyId: "rzp_test_x", orderId: "order_1", amount: 500000, bookingNumber: "MA26-1001", customerName: "Asha", phone: "9876543210", email: null, payMethod: "ANY",
};

/** An error that the pretend server answers with. No status means that the network is down. */
export class Refusal { constructor(public status: number, public detail?: string) {} }
export interface Call { method: string; path: string; body: any; headers: Record<string, string> }
/** Every call that the page made, in order. */
export const calls: Call[] = [];
/** The changes that the page asked for, such as "POST /bookings". */
export const changes = () => calls.filter((c) => c.method !== "GET").map((c) => `${c.method} ${c.path}`);
/** The last call to this address. */
export const last = (method: string, path: string) => calls.findLast((c) => c.method === method && c.path === path);

/** Starts a pretend server. Give it an answer, or a function that makes one, for each "METHOD /path" beyond the usual ones. */
export function server(answers: Record<string, unknown>) {
  const all: Record<string, unknown> = { "GET /config": config, "GET /me": null, "GET /cart": [], "GET /vehicles": [scooter, bike], ...answers };
  vi.stubGlobal("fetch", vi.fn(async (url: string, init: RequestInit = {}) => {
    const call: Call = { method: init.method ?? "GET", path: url.replace(/^\/api/, ""), headers: (init.headers ?? {}) as Record<string, string>,
      body: typeof init.body === "string" ? JSON.parse(init.body) : init.body };
    calls.push(call);
    const key = `${call.method} ${call.path}`;
    const answer = !(key in all) ? new Refusal(404, `The test has no answer for ${key}`) : typeof all[key] === "function" ? await all[key](call) : all[key];
    if (answer instanceof Refusal) {
      if (!answer.status) throw new TypeError("network");
      return new Response(answer.detail ? JSON.stringify({ detail: answer.detail }) : "<html>", { status: answer.status });
    }
    return new Response(answer == null ? "" : JSON.stringify(answer));
  }));
}

/** Goes to another page, as a link does. */
export let go: (to: To, options?: NavigateOptions) => void;
/** The address that the visitor is at now, with what the last page passed on. */
export let here: ReturnType<typeof useLocation>;
/** What the whole store shares now. */
export let store: ReturnType<typeof useStore>;

/** Does what the frame around every page does, and lets a test look inside. */
function Frame() {
  const navigate = useNavigate();
  here = useLocation();
  store = useStore();
  go = (to, options) => { act(() => { navigate(to, options); }); };
  const { loadVehicles } = store;
  useEffect(loadVehicles, [loadVehicles]);
  return null;
}

/** Shows a page inside the store. "path" is the route it belongs to, and it disappears when the visitor leaves that route. */
export function show(page: ReactNode, { at = "/", path }: { at?: string | { pathname: string; search?: string; state?: unknown }; path?: string } = {}) {
  const user = userEvent.setup();
  const view = render(<StoreProvider><MemoryRouter initialEntries={[at]}>
    <Frame />{path ? <Routes><Route path={path} element={page} /><Route path="*" element={null} /></Routes> : page}
  </MemoryRouter></StoreProvider>);
  return { user, ...view };
}
