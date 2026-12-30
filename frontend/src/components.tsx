import { useEffect, type ReactNode } from "react";
import { Link } from "react-router";
import type { BookingStatus, Vehicle } from "./api";
import { Drawing } from "./drawings";
import { FUELS, STATUSES, fullName, rupees, summary } from "./format";

export function useTitle(title: string) {
  useEffect(() => { document.title = title ? `${title} | Maitra Automobiles` : "Maitra Automobiles"; }, [title]);
}

/**
 * An Indian number plate. Its colours follow the real rules: green for electric, yellow for commercial,
 * white for everything else.
 */
export function Plate({ children, kind = "private", large }: { children: ReactNode; kind?: "private" | "electric" | "commercial"; large?: boolean }) {
  return <span className={`plate plate-${kind}${large ? " plate-large" : ""}`}><span className="plate-ind" aria-hidden="true">IND</span><span>{children}</span></span>;
}

export const plateKind = (v: Vehicle) => (v.fuel === "ELECTRIC" ? "electric" : v.category === "COMMERCIAL" ? "commercial" : "private");

export function VehicleCard({ vehicle: v }: { vehicle: Vehicle }) {
  return (
    <Link to={`/vehicles/${v.id}`} className={`card${v.stock ? "" : " card-sold"}`}>
      <VehiclePicture vehicle={v} />
      <div className="card-body">
        <Plate kind={plateKind(v)}>{v.modelYear} {FUELS[v.fuel]}</Plate>
        <h3>{fullName(v)}</h3>
        <p className="muted">{summary(v)}</p>
        <p className="card-price">{rupees(v.price)}</p>
        <p className="card-deposit">{v.stock ? <>Book with {rupees(v.deposit)}</> : "Booked out"}</p>
      </div>
    </Link>
  );
}

export function VehiclePicture({ vehicle: v, imageId = v.imageIds[0] }: { vehicle: Vehicle; imageId?: number }) {
  return (
    <div className="picture">
      {imageId ? <img src={`/api/images/${imageId}`} alt={fullName(v)} loading="lazy" /> : <Drawing vehicle={v} />}
    </div>
  );
}

export function Status({ value }: { value: BookingStatus }) {
  return <span className={`status status-${value.toLowerCase()}`}>{STATUSES[value]}</span>;
}

export function Problem({ children }: { children: ReactNode }) {
  return children ? <p className="problem" role="alert">{children}</p> : null;
}

export function Waiting() {
  return <p className="waiting" role="status">Loading…</p>;
}

export function Field({ label, hint, children }: { label: string; hint?: string; children: ReactNode }) {
  return <label className="field"><span>{label}</span>{children}{hint && <small>{hint}</small>}</label>;
}
