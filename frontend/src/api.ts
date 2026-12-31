export type Category = "SCOOTER" | "MOTORCYCLE";
export type BookingStatus = "PENDING_PAYMENT" | "EXPIRED" | "CONFIRMED" | "READY" | "DELIVERED" | "CANCELLED";

export interface Vehicle {
  id: number; name: string; brand: string; tagline: string; category: Category;
  modelYear: number; kmDriven: number; colour: string; description: string; price: number; deposit: number;
  stock: number; imageIds: number[];
  /** Null when they are not known. */
  rangeKm: number | null; topSpeed: number | null; batteryKwh: number | null; chargeHours: number | null;
}
export interface Item { vehicleId: number; vehicleName: string; price: number; deposit: number }
export interface Booking {
  number: string; status: BookingStatus; items: Item[]; priceTotal: number; depositTotal: number;
  customerName: string; phone: string;
  /** The customer collects the vehicle, so there is no address. */
  atStore: boolean; address: string | null; city: string | null; state: string | null; pincode: string | null;
  createdAt: string; paidAt: string | null; holdExpiresAt: string | null;
}
/** What the payment window offers. An admin can choose it with the customer. */
export type PayMethod = "UPI" | "CARD" | "OTHER" | "ANY";
export interface Checkout { mode: "razorpay" | "demo"; keyId: string; orderId: string; amount: number; bookingNumber: string; customerName: string; phone: string; email: string | null; payMethod: PayMethod }
/** A page of the business on another site, such as Facebook. */
export interface SocialLink { name: string; url: string }
export interface Config {
  business: { name: string; phone: string; email: string; address: string };
  googleLogin: boolean; testStore: boolean;
  /** Text messages can be sent. */
  mobileCodes: boolean;
  loginWays: { email: boolean; mobile: boolean };
  links: SocialLink[];
}
/** The email or the phone can be null, but never both. A newcomer has never logged in before. */
export interface Me { email: string | null; phone: string | null; name: string; admin: boolean; hasPassword: boolean; newcomer: boolean }

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

/** Reads the token that the server wants back with every change. It proves that the request comes from our own page. */
function csrfToken() {
  return document.cookie.split("; ").find((c) => c.startsWith("XSRF-TOKEN="))?.slice("XSRF-TOKEN=".length);
}

/** A page that waits longer than this for the server is told that it did not answer. */
const PATIENCE = 20_000;

/** Calls the server and gives its answer. Calls csrfToken for changes. Throws an ApiError with a message that can be shown. */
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
    res = await fetch(`/api${path}`, {
      method, headers, body: body === undefined ? undefined : isFile ? body : JSON.stringify(body),
      signal: method === "GET" ? AbortSignal.timeout(PATIENCE) : undefined,
    });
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

/** Asks again and again until the server answers, because it may still be starting. A clear "no" is passed on. */
export async function untilAnswered<T>(ask: () => Promise<T>, silent: (yes: boolean) => void): Promise<T> {
  for (let wait = 1000; ; wait = Math.min(wait * 1.5, 5000)) {
    try {
      const answer = await ask();
      silent(false);
      return answer;
    } catch (e) {
      if (e instanceof ApiError && e.status > 0 && e.status < 500) throw e;
      silent(true);
      await new Promise((r) => setTimeout(r, wait));
    }
  }
}

/** Reads something from the server. Calls api. */
export const get = <T,>(path: string) => api<T>("GET", path);
/** Gives the text to show for any error. */
export const message = (e: unknown) => (e instanceof Error ? e.message : "Something went wrong. Please try again.");
