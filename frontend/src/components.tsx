import { useEffect, type ComponentProps, type ReactNode } from "react";
import type { BookingStatus, Vehicle } from "./api";
import { Drawing, Wheel, scene } from "./drawings";
import { STATUSES, fullName, localPhone } from "./format";

/** Sets the title of the browser tab. */
export function useTitle(title: string) {
  useEffect(() => { document.title = title ? `${title} | Maitra Automobiles` : "Maitra Automobiles"; }, [title]);
}

/** Shows a booking number the way an Indian number plate shows a registration. */
export function Plate({ children, large }: { children: ReactNode; large?: boolean }) {
  return <span className={`plate${large ? " plate-large" : ""}`}><span className="plate-ind" aria-hidden="true">IND</span><span>{children}</span></span>;
}

/** The arrow after the text of a button. */
export const Arrow = () => <span className="arrow" aria-hidden="true">→</span>;

/** A vehicle's photo, or a drawing in front of a painted scene. */
export function VehiclePicture({ vehicle: v, imageId = v.imageIds[0] }: { vehicle: Vehicle; imageId?: number }) {
  return imageId
    ? <div className="picture"><img src={`/api/images/${imageId}`} alt={fullName(v)} loading="lazy" /></div>
    : <div className={`picture scene-${scene(v.colour)}`}><Drawing vehicle={v} /></div>;
}

/** The brand in heavy type and the model in light type. */
export const VehicleName = ({ vehicle: v }: { vehicle: Vehicle }) => <><b>{v.brand}</b> {v.name}</>;

/** The coloured label with the status of a booking. */
export function Status({ value }: { value: BookingStatus }) {
  return <span className={`status status-${value.toLowerCase()}`}>{STATUSES[value]}</span>;
}

/** An error message. Shows nothing when there is no text. */
export function Problem({ children }: { children: ReactNode }) {
  return children ? <p className="problem" role="alert">{children}</p> : null;
}

/** A turning wheel for while something loads. */
export function Waiting() {
  return <p className="waiting" role="status"><svg viewBox="0 0 40 40" width="28" height="28" aria-hidden="true"><Wheel x={20} y={20} r={19} /></svg>Loading…</p>;
}

/** A box of a form with its label, and a hint under it. */
export function Field({ label, hint, children }: { label: string; hint?: string; children: ReactNode }) {
  return <label className="field"><span>{label}</span>{children}{hint && <small>{hint}</small>}</label>;
}

/** A box for a mobile number. It takes away a 91 or 0 that someone typed in front. */
export const PhoneInput = (props: ComponentProps<"input">) => (
  <input name="phone" type="tel" autoComplete="tel-national" onBlur={(e) => { e.currentTarget.value = localPhone(e.currentTarget.value); }} required {...props} />
);

/** A circle and a tick that draw themselves. */
export const Tick = () => (
  <svg className="tick" viewBox="0 0 48 48" fill="none" stroke="#1f7a3a" strokeWidth="3.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true"><circle cx="24" cy="24" r="21" pathLength="1" /><path d="M15 25l6.5 6.5L34 18" pathLength="1" /></svg>
);

/** The flag of India, beside mobile numbers. */
export const Flag = () => (
  <svg viewBox="0 0 27 18" width="27" height="18" aria-hidden="true"><path fill="#f93" d="M0 0h27v6H0z" /><path fill="#fff" d="M0 6h27v6H0z" /><path fill="#138808" d="M0 12h27v6H0z" /><circle cx="13.5" cy="9" r="2.3" fill="none" stroke="#000080" strokeWidth=".8" /></svg>
);
