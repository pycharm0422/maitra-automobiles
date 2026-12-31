import type { BookingStatus, PayMethod } from "../../api";

export interface PaymentRequest {
  number: string; status: BookingStatus; customerName: string; phone: string; email: string | null; vehicle: string;
  amount: number; balance: number; payMethod: PayMethod; payToken: string;
  createdAt: string; holdExpiresAt: string | null; paidAt: string | null;
}
/** How the link gets to the customer. */
export type Via = "EMAIL" | "WHATSAPP";
/** The customer can still pay. A request that ran out of time can be paid too, if the vehicle is still in stock. */
export const isOpen = (r: PaymentRequest) => r.status === "PENDING_PAYMENT" || r.status === "EXPIRED";
