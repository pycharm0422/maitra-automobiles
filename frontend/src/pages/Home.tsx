import { useState } from "react";
import { get, type Category, type Fuel, type Vehicle } from "../api";
import { Problem, VehicleCard, Waiting, useTitle } from "../components";
import { CATEGORIES, FUELS } from "../format";
import { useLoad } from "../store";

type Sort = "featured" | "low" | "high" | "new";

export function Home() {
  useTitle("");
  const { data, error, reload } = useLoad(() => get<Vehicle[]>("/vehicles"));
  const [text, setText] = useState("");
  const [category, setCategory] = useState<Category | "">("");
  const [fuel, setFuel] = useState<Fuel | "">("");
  const [sort, setSort] = useState<Sort>("featured");

  const words = text.toLowerCase().split(/\s+/).filter(Boolean);
  const shown = (data ?? []).filter((v) => {
    const all = `${v.brand} ${v.name} ${CATEGORIES[v.category]} ${FUELS[v.fuel]} ${v.colour} ${v.modelYear}`.toLowerCase();
    return (!category || v.category === category) && (!fuel || v.fuel === fuel) && words.every((w) => all.includes(w));
  });
  if (sort === "low") shown.sort((a, b) => a.price - b.price);
  if (sort === "high") shown.sort((a, b) => b.price - a.price);
  if (sort === "new") shown.sort((a, b) => b.modelYear - a.modelYear);

  const categories = (Object.keys(CATEGORIES) as Category[]).filter((c) => data?.some((v) => v.category === c));
  const fuels = (Object.keys(FUELS) as Fuel[]).filter((f) => data?.some((v) => v.fuel === f));

  return (
    <>
      <section className="intro">
        <h1>Pick your vehicle. Hold it with a small deposit.</h1>
        <p>Pay the deposit online and settle the balance with us in person.</p>
      </section>
      <section className="filters" aria-label="Find a vehicle">
        <input type="search" placeholder="Search by name, fuel or colour" aria-label="Search vehicles" value={text} onChange={(e) => setText(e.target.value)} />
        <select aria-label="Fuel" value={fuel} onChange={(e) => setFuel(e.target.value as Fuel | "")}>
          <option value="">Any fuel</option>
          {fuels.map((f) => <option key={f} value={f}>{FUELS[f]}</option>)}
        </select>
        <select aria-label="Sort by" value={sort} onChange={(e) => setSort(e.target.value as Sort)}>
          <option value="featured">Featured first</option><option value="low">Price: low to high</option>
          <option value="high">Price: high to low</option><option value="new">Newest first</option>
        </select>
        <div className="chips" role="group" aria-label="Type">
          <button aria-pressed={!category} onClick={() => setCategory("")}>All</button>
          {categories.map((c) => <button key={c} aria-pressed={category === c} onClick={() => setCategory(c)}>{CATEGORIES[c]}</button>)}
        </div>
      </section>
      {error && <Problem>{error} <button className="link" onClick={reload}>Try again</button></Problem>}
      {!data && !error && <Waiting />}
      {data && <p className="result-count" role="status">{shown.length} {shown.length === 1 ? "vehicle" : "vehicles"}</p>}
      <div className="grid">{shown.map((v) => <VehicleCard key={v.id} vehicle={v} />)}</div>
      {data && shown.length === 0 && (
        <p className="empty">Nothing matches these filters. <button className="link" onClick={() => { setText(""); setCategory(""); setFuel(""); }}>Clear filters</button></p>
      )}
    </>
  );
}
