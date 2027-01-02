import type { Booking, BookingStatus, Category, PayMethod, Vehicle } from "./api";

const inr = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 0 });
/** Writes an amount the Indian way, such as ₹1,05,000. */
export const rupees = (n: number) => inr.format(n);
/** Writes a number the Indian way, such as 1,05,000. */
export const number = (n: number) => new Intl.NumberFormat("en-IN").format(n);

const day = new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short", year: "numeric", timeZone: "Asia/Kolkata" });
const moment = new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short", hour: "numeric", minute: "2-digit", timeZone: "Asia/Kolkata" });
/** Writes a day in Indian time, such as 31 Dec 2026. */
export const date = (s: string) => day.format(new Date(s));
/** Writes a day and time in Indian time, such as 31 Dec, 2:58 pm. */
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
export const PAY_METHODS: Record<PayMethod, { name: string; by: string }> = {
  UPI: { name: "UPI", by: " by UPI" }, CARD: { name: "Card", by: " by card" }, OTHER: { name: "Other: net banking or wallet", by: "" },
  ANY: { name: "Customer decides while paying", by: "" },
};
/** Writes how far a vehicle has been driven, or "New". */
export const kilometres = (v: Vehicle) => (v.kmDriven === 0 ? "New" : `${number(v.kmDriven)} km`);
/** The one line under a vehicle's name in lists. */
export const summary = (v: Vehicle) =>
  v.rangeKm ? `${v.rangeKm} km range${v.topSpeed ? `, ${v.topSpeed} km/h` : ""}` : `${CATEGORIES[v.category]}, ${kilometres(v).toLowerCase()}`;
/** Gives the brand and the model together. */
export const fullName = (v: Vehicle) => `${v.brand} ${v.name}`;

/** A mobile number as people in India write it: ten digits, without the +91, 91 or 0 in front. */
export function localPhone(typed: string) {
  const digits = typed.replace(/\D/g, "");
  if (typed.trim().startsWith("+91")) return digits.slice(2);
  if (digits.length === 12 && digits.startsWith("91")) return digits.slice(2);
  if (digits.length === 11 && digits.startsWith("0")) return digits.slice(1);
  return digits.length === 10 ? digits : typed.trim();
}
/** An email stays as it is, and a mobile number loses its 91. */
export const tidyContact = (typed: string) => (/[a-z@]/i.test(typed) ? typed.trim() : localPhone(typed));
/** Makes the link that calls a number. Calls localPhone. */
export const dial = (phone: string) => `tel:+91${localPhone(phone)}`;

/** The number for a contact form. The made-up admin number of the test profiles is left out, because nobody can call it. */
export const callable = (phone?: string | null) => (phone && /^\+91[6-9]\d{9}$/.test(phone) ? localPhone(phone) : "");
/** Whether what is paid online is the whole price, so nothing is left to pay at the store. */
export const inFull = (price: number, online: number) => online === price;
/** Whether a booking still waits for its payment. The server refuses a payment for any other. */
export const canBePaid = (b: Booking) => ["PENDING_PAYMENT", "EXPIRED"].includes(b.status);
