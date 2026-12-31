import { useState } from "react";
import type { Category, Vehicle } from "../api";
import { Problem, Waiting, useTitle } from "../components";
import { KINDS } from "../format";
import { useSlidingOrder } from "../motion";
import { useStore } from "../store";
import { VehicleCard } from "../VehicleCard";

/** To add a way to sort, add a line here. */
const SORTS: Record<string, { label: string; compare?: (a: Vehicle, b: Vehicle) => number }> = {
  featured: { label: "Featured first" },
  low: { label: "Price: low to high", compare: (a, b) => a.price - b.price },
  high: { label: "Price: high to low", compare: (a, b) => b.price - a.price },
  range: { label: "Longest range", compare: (a, b) => (b.rangeKm ?? 0) - (a.rangeKm ?? 0) },
  speed: { label: "Highest top speed", compare: (a, b) => (b.topSpeed ?? 0) - (a.topSpeed ?? 0) },
};

/** Every scooter, or every bike. */
export function Catalogue({ category }: { category: Category }) {
  const { plural } = KINDS[category];
  useTitle(plural);
  const { vehicles, vehiclesError, loadVehicles } = useStore();
  const [text, setText] = useState("");
  const [sort, setSort] = useState("featured");

  const words = text.toLowerCase().split(/\s+/).filter(Boolean);
  /** Keeps the vehicles that have every word of the search in their name, tagline or colour. */
  const shown = (vehicles ?? []).filter((v) => {
    const all = `${v.brand} ${v.name} ${v.tagline} ${v.colour}`.toLowerCase();
    return v.category === category && words.every((w) => all.includes(w));
  });
  const compare = SORTS[sort].compare;
  if (compare) shown.sort(compare);

  const list = useSlidingOrder<HTMLDivElement>(shown.map((v) => v.id).join());

  return (
    <>
      <h1>{plural}</h1>
      <div className="filters">
        <input type="search" placeholder="Search by name or colour" aria-label={`Search ${plural.toLowerCase()}`} value={text} onChange={(e) => setText(e.target.value)} />
        <select aria-label="Sort by" value={sort} onChange={(e) => setSort(e.target.value)}>
          {Object.entries(SORTS).map(([key, s]) => <option key={key} value={key}>{s.label}</option>)}
        </select>
      </div>
      {vehiclesError && <Problem>{vehiclesError} <button className="link" onClick={loadVehicles}>Try again</button></Problem>}
      {!vehicles && !vehiclesError && <Waiting />}
      <div className="grid" ref={list}>{shown.map((v) => <VehicleCard key={v.id} vehicle={v} />)}</div>
      {vehicles && !shown.length && <p className="empty">{text ? <>Nothing matches. <button className="link" onClick={() => setText("")}>Clear search</button></> : `No ${plural.toLowerCase()} on sale right now.`}</p>}
    </>
  );
}
