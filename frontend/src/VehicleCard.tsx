import { Link } from "react-router";
import type { Vehicle } from "./api";
import { Arrow, Problem, VehicleName, VehiclePicture } from "./components";
import { rupees, summary } from "./format";
import { useReveal } from "./motion";
import { useBuy } from "./useBuy";

/** The picture and name open the vehicle's page. "wide" puts the price beside the buttons. */
export function VehicleCard({ vehicle: v, wide }: { vehicle: Vehicle; wide?: boolean }) {
  const { buy, busy, problem } = useBuy();
  const card = useReveal<HTMLElement>();
  const page = `/vehicles/${v.id}`;
  return (
    <article ref={card} className={`card${wide ? " card-wide" : ""}`}>
      <Link to={page} className="card-top">
        <VehiclePicture vehicle={v} />
        <h3><VehicleName vehicle={v} /></h3>
        <p>{v.tagline || summary(v)}</p>
      </Link>
      <div className="card-foot">
        <p className="price"><small>Price</small>{rupees(v.price)}<small>{v.stock ? <>Book with {rupees(v.deposit)}</> : "Booked out"}</small></p>
        <div className="card-actions">
          <Link className="button" to={page}>Explore {v.name} <Arrow /></Link>
          {v.stock > 0
            ? <button className="button quiet" disabled={busy} onClick={() => buy(v)} aria-label={`Buy ${v.name} now`}>Buy now <Arrow /></button>
            : <Link className="button quiet" to={`${page}?enquire`}>Enquire <Arrow /></Link>}
        </div>
        <Problem>{problem}</Problem>
      </div>
    </article>
  );
}
