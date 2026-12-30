import { useEffect, type ReactNode } from "react";
import { Link } from "react-router";
import type { BookingStatus, Category, Vehicle } from "./api";
import { CATEGORIES, FUELS, STATUSES, fullName, kilometres, rupees } from "./format";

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
        <p className="muted">{CATEGORIES[v.category]}, {kilometres(v).toLowerCase()}</p>
        <p className="card-price">{rupees(v.price)}</p>
        <p className="card-deposit">{v.stock ? <>Book with {rupees(v.deposit)}</> : "Booked out"}</p>
      </div>
    </Link>
  );
}

export function VehiclePicture({ vehicle: v, imageId = v.imageIds[0] }: { vehicle: Vehicle; imageId?: number }) {
  return (
    <div className="picture">
      {imageId ? <img src={`/api/images/${imageId}`} alt={fullName(v)} loading="lazy" /> : <Silhouette category={v.category} colour={paint(v.colour)} />}
    </div>
  );
}

function paint(colour: string) {
  const c = colour.toLowerCase();
  const known: [string, string][] = [["white", "#e9ecef"], ["silver", "#b8c0c8"], ["grey", "#6c757d"], ["black", "#2b2f36"], ["blue", "#2f4b8f"],
    ["green", "#3f6b52"], ["mint", "#8fcfb3"], ["bronze", "#a9764a"], ["red", "#b3352d"], ["yellow", "#e0ac1f"], ["orange", "#d9722b"], ["brown", "#7a5238"]];
  return known.find(([name]) => c.includes(name))?.[1] ?? "#7d8ca3";
}

const BODIES: Partial<Record<Category, { body: string; glass: string; wheels: [number, number] }>> = {
  HATCHBACK: { body: "M42 92 Q40 74 54 69 L82 44 Q88 39 98 39 H156 Q168 39 175 47 L193 67 Q203 71 203 82 V92 Z", glass: "M72 66 L92 48 H122 V66 Z M129 48 H157 Q163 48 167 53 L177 66 H129 Z", wheels: [75, 172] },
  SEDAN: { body: "M22 92 Q20 74 38 70 L76 65 L98 44 Q103 39 113 39 H150 Q160 39 167 45 L190 64 L214 68 Q222 71 222 82 V92 Z", glass: "M89 65 L106 48 H129 V65 Z M136 48 H151 Q157 48 162 52 L177 65 H136 Z", wheels: [65, 180] },
  SUV: { body: "M28 94 Q26 68 40 63 L74 58 L94 34 Q98 29 108 29 H190 Q201 29 204 39 L212 64 V94 Z", glass: "M86 58 L103 38 H132 V58 Z M139 38 H168 V58 H139 Z M175 38 H190 Q195 38 196 43 L200 58 H175 Z", wheels: [70, 174] },
  MPV: { body: "M24 93 Q22 72 36 66 L62 58 L92 32 Q97 28 107 28 H198 Q210 28 212 40 L216 66 V93 Z", glass: "M76 58 L100 37 H122 V58 Z M129 37 H162 V58 H129 Z M169 37 H196 Q202 37 203 43 L205 58 H169 Z", wheels: [64, 180] },
  COMMERCIAL: { body: "M22 94 V74 Q22 66 32 64 L48 61 L62 36 Q65 31 73 31 H112 Q118 31 118 37 V62 H222 V94 Z", glass: "M60 60 L71 40 H109 V60 Z", wheels: [60, 184] },
};

/** A drawing used until the vehicle has a photo. */
function Silhouette({ category, colour }: { category: Category; colour: string }) {
  const wheel = (x: number, y: number, r: number) => (
    <g key={x}><circle cx={x} cy={y} r={r} fill="#1d2128" /><circle cx={x} cy={y} r={r * 0.55} fill="#c9ced6" /><circle cx={x} cy={y} r={r * 0.16} fill="#1d2128" /></g>
  );
  const shape = BODIES[category];
  return (
    <svg viewBox="0 0 244 122" role="img" aria-label={`Drawing of a ${CATEGORIES[category].toLowerCase()}. No photo yet.`}>
      <ellipse cx="122" cy="110" rx="104" ry="4" fill="#14213d" opacity=".12" />
      {shape && <>
        <path d={shape.body} fill={colour} stroke="#1d2128" strokeOpacity=".35" />
        <path d={shape.glass} fill="#26303f" />
        <path d="M48 80 H198" stroke="#1d2128" strokeOpacity=".22" />
        {shape.wheels.map((x) => wheel(x, 92, 17))}
      </>}
      {category === "MOTORCYCLE" && <g fill="none" strokeLinecap="round" strokeLinejoin="round">
        {wheel(66, 86, 23)}{wheel(180, 86, 23)}
        <path d="M66 86 L88 40 M180 86 L142 74 L104 76" stroke="#4a515c" strokeWidth="6" />
        <path d="M80 34 L98 31" stroke="#1d2128" strokeWidth="6" />
        <path d="M92 47 Q112 34 136 46 L142 58 L100 64 Z" fill={colour} stroke="#1d2128" strokeOpacity=".35" />
        <path d="M137 48 L186 42 L176 56 L143 60 Z" fill="#1d2128" />
        <path d="M104 66 H140 L136 92 H112 Z" fill="#3b424d" />
        <path d="M130 94 L188 100" stroke="#8b939f" strokeWidth="6" />
      </g>}
      {category === "SCOOTER" && <g strokeLinecap="round" strokeLinejoin="round">
        {wheel(72, 94, 16)}{wheel(174, 94, 16)}
        <path d="M72 94 L90 34" stroke="#4a515c" strokeWidth="6" />
        <path d="M78 32 L98 28" stroke="#1d2128" strokeWidth="6" />
        <path d="M84 40 L97 38 L106 84 H134 L142 60 H190 Q202 76 194 90 H94 Q82 84 84 40 Z" fill={colour} stroke="#1d2128" strokeOpacity=".35" />
        <path d="M138 50 H190 Q196 55 190 61 H140 Z" fill="#1d2128" />
      </g>}
    </svg>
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
