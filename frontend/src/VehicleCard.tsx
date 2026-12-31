import { Link } from "react-router";
import type { Vehicle } from "./api";
import { Arrow, Problem, VehicleName, VehiclePicture } from "./components";
import { rupees, summary } from "./format";
import { useReveal } from "./motion";
import { growFrom } from "./Pages";
import { useBuy } from "./useBuy";

/** The picture and name open the vehicle's page. "wide" puts the price beside the buttons. */
export function VehicleCard({ vehicle: v, wide }: { vehicle: Vehicle; wide?: boolean }) {
  const { buy, busy, problem } = useBuy();
  const card = useReveal<HTMLElement>();
  /** Prepares the picture to grow into the vehicle's page. Calls growFrom. */
  const open = () => growFrom(card.current);
  const page = `/vehicles/${v.id}`;
  return (
    <article ref={card} className={`card${wide ? " card-wide" : ""}`}>
      <Link to={page} className="card-top" onClick={open}>
        <VehiclePicture vehicle={v} />
        <h3><VehicleName vehicle={v} /></h3>
        <p>{v.tagline || summary(v)}</p>
      </Link>
      <div className="card-foot">
        <p className="price"><small>Price</small>{rupees(v.price)}<small>{v.stock ? <>Book with {rupees(v.deposit)}</> : "Out of stock"}</small></p>
        <div className="card-actions">
          <Link className="button" to={page} onClick={open}>Explore {v.name} <Arrow /></Link>
          {v.stock > 0
            ? <button className="button quiet" disabled={busy} aria-busy={busy} onClick={() => buy(v)} aria-label={`Buy ${v.name} now`}>Buy now <Arrow /></button>
            : <Link className="button quiet" to={`${page}?enquire`}>Enquire <Arrow /></Link>}
        </div>
        <Problem>{problem}</Problem>
      </div>
    </article>
  );
}
