import type { BookingStatus, Category, Vehicle } from "./api";

const inr = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 0 });
export const rupees = (n: number) => inr.format(n);
export const number = (n: number) => new Intl.NumberFormat("en-IN").format(n);

const day = new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short", year: "numeric", timeZone: "Asia/Kolkata" });
const moment = new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short", hour: "numeric", minute: "2-digit", timeZone: "Asia/Kolkata" });
export const date = (s: string) => day.format(new Date(s));
export const dateTime = (s: string) => moment.format(new Date(s));

export const CATEGORIES: Record<Category, string> = {
  SCOOTER: "Scooter", MOTORCYCLE: "Bike",
};
/** The two kinds of vehicle the store sells, and the page that lists each. */
export const KINDS: Record<Category, { plural: string; path: string }> = {
  SCOOTER: { plural: "Scooters", path: "/scooters" }, MOTORCYCLE: { plural: "Bikes", path: "/bikes" },
};
export const STATUSES: Record<BookingStatus, string> = {
  PENDING_PAYMENT: "Payment pending", EXPIRED: "Not paid", CONFIRMED: "Confirmed", READY: "Ready for delivery",
  DELIVERED: "Delivered", CANCELLED: "Cancelled",
};
export const kilometres = (v: Vehicle) => (v.kmDriven === 0 ? "New" : `${number(v.kmDriven)} km`);
/** The one line under a vehicle's name in lists. */
export const summary = (v: Vehicle) =>
  v.rangeKm ? `${v.rangeKm} km range${v.topSpeed ? `, ${v.topSpeed} km/h` : ""}` : `${CATEGORIES[v.category]}, ${kilometres(v).toLowerCase()}`;
export const fullName = (v: Vehicle) => `${v.brand} ${v.name}`;

/** The number for a contact form. The made-up admin number of the test profiles is left out, because nobody can call it. */
export const callable = (phone?: string | null) => (phone && /^\+91[6-9]\d{9}$/.test(phone) ? phone : "");
