export type Category = "SCOOTER" | "MOTORCYCLE";
export type Fuel = "PETROL" | "DIESEL" | "CNG" | "ELECTRIC" | "HYBRID";
export type BookingStatus = "PENDING_PAYMENT" | "EXPIRED" | "CONFIRMED" | "READY" | "DELIVERED" | "CANCELLED";

export interface Vehicle {
  id: number; name: string; brand: string; tagline: string; category: Category; fuel: Fuel; transmission: "MANUAL" | "AUTOMATIC";
  modelYear: number; kmDriven: number; colour: string; description: string; price: number; deposit: number;
  stock: number; imageIds: number[];
  /** Null when they do not apply, as for a petrol vehicle. */
  rangeKm: number | null; topSpeed: number | null; batteryKwh: number | null; chargeHours: number | null;
}
export interface Item { vehicleId: number; vehicleName: string; price: number; deposit: number }
export interface Booking {
  number: string; status: BookingStatus; items: Item[]; priceTotal: number; depositTotal: number;
  customerName: string; phone: string; address: string; city: string; state: string; pincode: string;
  createdAt: string; paidAt: string | null; holdExpiresAt: string | null;
}
export interface Checkout { mode: "razorpay" | "demo"; keyId: string; orderId: string; amount: number; bookingNumber: string }
export interface Config {
  business: { name: string; phone: string; email: string; address: string };
  googleLogin: boolean; demoPayments: boolean; mobileCodes: boolean;
}
/** The email or the phone can be null, but never both. */
export interface Me { email: string | null; phone: string | null; name: string; admin: boolean; hasPassword: boolean }

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

function csrfToken() {
  return document.cookie.split("; ").find((c) => c.startsWith("XSRF-TOKEN="))?.slice("XSRF-TOKEN=".length);
}

export async function api<T = void>(method: "GET" | "POST" | "PUT" | "DELETE", path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  if (method !== "GET") {
    // The server sets this cookie on any read. It can be missing right after logging out.
    if (!csrfToken()) await fetch("/api/config");
    headers["X-XSRF-TOKEN"] = csrfToken() ?? "";
  }
  const isFile = body instanceof FormData;
  if (body !== undefined && !isFile) headers["Content-Type"] = "application/json";
  let res: Response;
  try {
    res = await fetch(`/api${path}`, { method, headers, body: body === undefined ? undefined : isFile ? body : JSON.stringify(body) });
  } catch {
    throw new ApiError(0, "We could not reach the store. Check your connection and try again.");
  }
  if (!res.ok) {
    const detail = await res.json().then((j) => j.detail as string | undefined).catch(() => undefined);
    throw new ApiError(res.status, detail ?? (res.status === 401 ? "Please log in again." : "Something went wrong. Please try again."));
  }
  const text = await res.text();
  return (text ? JSON.parse(text) : null) as T;
}

export const get = <T,>(path: string) => api<T>("GET", path);
export const message = (e: unknown) => (e instanceof Error ? e.message : "Something went wrong. Please try again.");
