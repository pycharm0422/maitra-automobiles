import { useRef } from "react";
import { Link } from "react-router";
import type { Vehicle } from "../api";
import { Problem, Waiting, useTitle } from "../components";
import { Drawing, type Drawn } from "../drawings";
import { KINDS, rupees } from "../format";
import { still } from "../motion";
import { useStore } from "../store";
import { VehicleCard } from "../VehicleCard";

const LINE_UP: Drawn[] = [
  { category: "SCOOTER", colour: "White", topSpeed: 60 },
  { category: "MOTORCYCLE", colour: "Racing red", topSpeed: 120 },
  { category: "SCOOTER", colour: "Yellow", topSpeed: 90 },
];

export function Home() {
  useTitle("");
  const { vehicles, vehiclesError, loadVehicles } = useStore();
  const scooters = vehicles?.filter((v) => v.category === "SCOOTER") ?? [];
  const bikes = vehicles?.filter((v) => v.category === "MOTORCYCLE") ?? [];
  const deposits = vehicles?.map((v) => v.deposit) ?? [];

  return (
    <>
      <section className="hero">
        <h1>Electric scooters and bikes</h1>
        <p>{deposits.length ? <>Book yours online from {rupees(Math.min(...deposits))}. Pay the balance with us in person.</> : "Book online and pay the balance with us in person."}</p>
        <div className="hero-actions"><Link className="button quiet" to="/scooters">See scooters</Link><Link className="button quiet" to="/bikes">See bikes</Link></div>
        <div className="line-up">{LINE_UP.map((d, i) => <Drawing key={i} vehicle={d} decorative />)}</div>
      </section>
      <div className="page">
        {vehiclesError && <Problem>{vehiclesError} <button className="link" onClick={loadVehicles}>Try again</button></Problem>}
        {!vehicles && !vehiclesError && <Waiting />}
        {scooters.length > 0 && <Row title="Scooters for every ride" vehicles={scooters} />}
        {bikes.length > 0 && <section className="shelf">
          <div className="shelf-head"><h2>Bikes that skip the petrol pump</h2><Link to={KINDS.MOTORCYCLE.path}>All bikes</Link></div>
          <div className="wide-grid">{bikes.map((v) => <VehicleCard key={v.id} vehicle={v} wide />)}</div>
        </section>}
      </div>
    </>
  );
}

/** One line of cards that slides sideways. */
function Row({ title, vehicles }: { title: string; vehicles: Vehicle[] }) {
  const track = useRef<HTMLDivElement>(null);
  const slide = (way: number) => track.current?.scrollBy({ left: way * 380, behavior: still() ? "auto" : "smooth" });
  return (
    <section className="shelf">
      <div className="shelf-head">
        <h2>{title}</h2>
        <div><Link to={KINDS.SCOOTER.path}>All scooters</Link>
          <button className="round" aria-label="Previous scooters" onClick={() => slide(-1)}>←</button><button className="round" aria-label="More scooters" onClick={() => slide(1)}>→</button></div>
      </div>
      <div className="track" ref={track}>{vehicles.map((v) => <VehicleCard key={v.id} vehicle={v} />)}</div>
    </section>
  );
}
