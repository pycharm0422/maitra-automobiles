import { useRef, useState } from "react";
import { Link } from "react-router";
import type { Vehicle } from "../api";
import { Problem, Waiting, useTitle } from "../components";
import { KINDS, rupees } from "../format";
import { still, useDrag } from "../motion";
import bikeRoad from "../photos/bike-road.webp";
import scooterRed from "../photos/scooter-red.webp";
import scooterWhite from "../photos/scooter-white.webp";
import { useStore } from "../store";
import { VehicleCard } from "../VehicleCard";

const COVERS = [
  { photo: scooterRed, alt: "A red Ola S1 Pro+ scooter", at: "72% 35%" },
  { photo: scooterWhite, alt: "A white Ola S1 X scooter", at: "73% 100%" },
  { photo: bikeRoad, alt: "A rider on a blue Ola Roadster X", at: "72% 0%" },
];
/** Each visit opens with one of the pictures, chosen at random. It stays the same until the page is loaded again. */
const cover = COVERS[Math.floor(Math.random() * COVERS.length)];

/** The first page, with a large picture and the vehicles. */
export function Home() {
  useTitle("");
  const { vehicles, vehiclesError, loadVehicles } = useStore();
  const scooters = vehicles?.filter((v) => v.category === "SCOOTER") ?? [];
  const bikes = vehicles?.filter((v) => v.category === "MOTORCYCLE") ?? [];
  const deposits = vehicles?.map((v) => v.deposit) ?? [];

  return (
    <>
      <section className="hero">
        <img src={cover.photo} alt={cover.alt} style={{ objectPosition: cover.at }} fetchPriority="high" />
        <div className="hero-text">
          <h1>Electric scooters and bikes</h1>
          <p>{deposits.length ? <>Book yours online from {rupees(Math.min(...deposits))}. Pay the balance with us in person.</> : "Book online and pay the balance with us in person."}</p>
          <div className="hero-actions"><Link className="button quiet" to="/scooters">See scooters</Link><Link className="button quiet" to="/bikes">See bikes</Link></div>
        </div>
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
  const [ends, setEnds] = useState({ start: true, end: false });
  useDrag(track);
  /** Checks whether the line is at its start or end, to switch the arrow buttons off. */
  const look = () => {
    const t = track.current!;
    setEnds({ start: t.scrollLeft < 8, end: t.scrollLeft + t.clientWidth > t.scrollWidth - 8 });
  };
  /** Moves the line by as many whole cards as fit on the screen. */
  const slide = (way: number) => {
    const t = track.current!;
    const card = t.children[1] ? (t.children[1] as HTMLElement).offsetLeft - (t.children[0] as HTMLElement).offsetLeft : t.clientWidth;
    t.scrollBy({ left: way * card * Math.max(1, Math.floor(t.clientWidth / card)), behavior: still() ? "auto" : "smooth" });
  };
  return (
    <section className="shelf">
      <div className="shelf-head">
        <h2>{title}</h2>
        <div><Link to={KINDS.SCOOTER.path}>All scooters</Link>
          <button className="round" aria-label="Previous scooters" disabled={ends.start} onClick={() => slide(-1)}>←</button><button className="round" aria-label="More scooters" disabled={ends.end} onClick={() => slide(1)}>→</button></div>
      </div>
      <div className="track" ref={track} onScroll={look}>{vehicles.map((v) => <VehicleCard key={v.id} vehicle={v} />)}</div>
    </section>
  );
}
