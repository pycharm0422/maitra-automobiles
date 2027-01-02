import type { ReactNode } from "react";
import { Link, useParams } from "react-router";
import { useTitle } from "../components";
import { Social } from "../Social";
import { useStore } from "../store";

/** Marks a business decision that only the owner can make. None may remain when the store opens. */
const Todo = ({ children }: { children: ReactNode }) => <mark>To confirm: {children}</mark>;

/** The pages about the business and its rules. The address says which one to show. */
export function PolicyPage() {
  const { page = "" } = useParams();
  const { config } = useStore();
  const b = config?.business;
  const contact = <>
    <p>Phone: {b?.phone ? <a href={`tel:${b.phone}`}>{b.phone}</a> : <Todo>phone number</Todo>}</p>
    <p>Email: {b?.email ? <a href={`mailto:${b.email}`}>{b.email}</a> : <Todo>email address</Todo>}</p>
    <p>Address: {b?.address || <Todo>business address</Todo>}</p>
  </>;

  const pages: Record<string, [string, ReactNode]> = {
    about: ["About us", <>
      <p>Maitra Automobiles sells electric scooters and bikes. You can choose one here, hold it with a deposit or pay in full, and complete the purchase with us directly.</p>
      <p><Todo>a few lines about the business, such as where it is and when it started</Todo></p></>],
    contact: ["Contact us", <>{contact}<p>To ask about a vehicle, open its page and choose Enquire.</p>
      {!!config?.links.length && <><h2>Follow us</h2><Social links={config.links} /></>}</>],
    pricing: ["Pricing", <>
      <p>All prices are in Indian rupees. Each vehicle page shows the full price, the booking deposit and the balance.</p>
      <p>You can pay the deposit or the full price online. The deposit counts towards the full price. We add no fee for paying online.</p>
      <p><Todo>whether prices include GST, registration, road tax and insurance</Todo></p></>],
    delivery: ["Delivery", <>
      <p>After your payment is received, we call you to arrange any balance, the paperwork, and collection or delivery. You can follow the status under My bookings.</p>
      <p><Todo>delivery areas, charges and usual time</Todo></p></>],
    refunds: ["Cancellation and refunds", <>
      <p>To cancel a booking, contact us with your booking number.</p>
      <p><Todo>whether a deposit or a full payment is refundable, how long customers have to cancel, and how many days a refund takes</Todo></p>
      <p>If you were charged twice, or the vehicle turns out to be unavailable, we refund the full amount to the way you paid.</p></>],
    terms: ["Terms and conditions", <>
      <p>A booking holds the vehicle for you. The sale is complete only when the full price is paid and the paperwork is signed.</p>
      <p>Starting a booking holds the vehicle for 30 minutes. If it is not paid for by then, others can book it.</p>
      <p>Photos may differ slightly from the actual vehicle. Please check the vehicle before paying the balance.</p>
      <p><Todo>how long a booked vehicle is held for the balance, and the legal name of the business</Todo></p></>],
    privacy: ["Privacy", <>
      <p>We store your name, email, phone number, address, cart, bookings and enquiries. We use them to run your bookings and to contact you about them.</p>
      <p>Razorpay handles payments. We never see or store your card or UPI details. Our email and SMS providers send login codes and booking messages. Passwords are stored only in a scrambled form that we cannot read. If you ask for a call, we use your name, number and PIN code to help you choose.</p>
      <p>We use only the cookies needed to keep you logged in and secure. To see or delete your data, <Link to="/pages/contact">contact us</Link>.</p></>],
  };
  const [title, body] = pages[page] ?? ["Page not found", <p key="x">This page does not exist.</p>];
  useTitle(title);
  return <section className="prose"><h1>{title}</h1>{body}</section>;
}
