import { useState } from "react";
import { Link, useLocation, useParams, useSearchParams } from "react-router";
import { get, type Vehicle } from "../api";
import { Arrow, Problem, VehicleName, VehiclePicture, Waiting, useTitle } from "../components";
import { EnquiryDialog } from "../EnquiryDialog";
import { CATEGORIES, KINDS, fullName, inFull, kilometres, rupees } from "../format";
import { countUp, useReveal } from "../motion";
import { useLoad, useStore } from "../store";
import { useBuy } from "../useBuy";

type Fact = [name: string, value: string | number | null | false];
/** Leaves out the details that nobody has filled in. */
const known = (facts: Fact[]) => facts.filter(([, value]) => Boolean(value));

/** The numbers buyers compare first. */
const highlights = (v: Vehicle) => known([
  ["Range", v.rangeKm && `${v.rangeKm} km`], ["Top speed", v.topSpeed && `${v.topSpeed} km/h`],
  ["Battery", v.batteryKwh && `${v.batteryKwh} kWh`], ["Full charge", v.chargeHours && `${v.chargeHours} hours`],
]);
/** Lists the details of a vehicle in the order of the page. Calls known. */
const details = (v: Vehicle) => known([
  ["Type", CATEGORIES[v.category]],
  ["Year", v.modelYear], ["Driven", kilometres(v)], ["Colour", v.colour],
]);

/** The page of the vehicle in the address. The key starts afresh for each vehicle, so nothing of the last one stays. Shows VehicleDetails. */
export function VehiclePage() {
  const { id } = useParams();
  return <VehicleDetails key={id} id={id} />;
}

/** One vehicle, with Buy now and Enquire. Loads it from /api/vehicles. */
function VehicleDetails({ id }: { id?: string }) {
  const [params, setParams] = useSearchParams();
  const { data, error } = useLoad(() => get<Vehicle>(`/vehicles/${id}`), id);
  const { vehicles } = useStore();
  // What the list already knew is shown at once, and the fresh details replace it.
  const v = data ?? vehicles?.find((x) => x.id === Number(id));
  // My bookings opens this page for a vehicle that the customer has already booked once.
  const { state } = useLocation();
  const { buy, busy, problem } = useBuy();
  const [photo, setPhoto] = useState<number>();
  useTitle(v ? fullName(v) : "Vehicle");

  if (error) return <section className="narrow"><h1>Vehicle not available</h1><Problem>{error}</Problem><Link className="button" to="/">See all vehicles</Link></section>;
  if (!v) return <Waiting />;
  const image = photo ?? v.imageIds[0];
  /** Opens or closes the enquiry window, through the address of the page. */
  const enquire = (open: boolean) => setParams(open ? { enquire: "" } : {}, { replace: true, state });

  return (
    <article>
      <p className="crumb"><Link to={KINDS[v.category].path}>{KINDS[v.category].plural}</Link></p>
      <div className="vehicle">
        <div>
          <VehiclePicture key={image} vehicle={v} imageId={image} />
          {v.imageIds.length > 1 && <div className="thumbs">
            {v.imageIds.map((i, n) => <button key={i} aria-label={`Photo ${n + 1}`} aria-pressed={image === i} onClick={() => setPhoto(i)}><img src={`/api/images/${i}`} alt="" /></button>)}
          </div>}
        </div>
        <aside>
          <h1 className="name"><VehicleName vehicle={v} /></h1>
          {v.tagline && <p className="tagline">{v.tagline}</p>}
          <p className="price"><small>Price</small>{rupees(v.price)}</p>
          {v.stock > 0
            ? (inFull(v.price, v.deposit) ? <p>Pay the full price online to book it.</p>
              : <p>Pay a deposit of {rupees(v.deposit)} now to book it, and the balance of {rupees(v.price - v.deposit)} to us directly. Or pay the full price online.</p>)
            : <p className="sold"><strong>Out of stock.</strong> Enquire and we will tell you when one is available.</p>}
          {v.stock > 0 && <button className="button wide" disabled={busy} aria-busy={busy} onClick={() => buy(v)}>{state?.booked ? "Book again" : "Buy now"} <Arrow /></button>}
          <button className={`button wide${v.stock > 0 ? " quiet" : ""}`} onClick={() => enquire(true)}>Enquire <Arrow /></button>
          <Problem>{problem}</Problem>
          {v.stock > 0 && <p className="stock">{v.stock === 1 ? "Only 1 available" : `${v.stock} available`}</p>}
        </aside>
      </div>
      <dl className="highlights">{highlights(v).map(([name, value]) => <Highlight key={name} name={name} value={value} />)}</dl>
      {v.description && <p className="description">{v.description}</p>}
      <dl className="specs">{details(v).map(([name, value]) => <div key={name}><dt>{name}</dt><dd>{value}</dd></div>)}</dl>
      {params.has("enquire") && <EnquiryDialog vehicle={v} close={() => enquire(false)} />}
    </article>
  );
}

/** One large number under the picture. Calls countUp when it comes into view. */
function Highlight({ name, value }: { name: string; value: Fact[1] }) {
  const box = useReveal<HTMLDivElement>((el) => countUp(el.querySelector("dd")!, String(value)));
  return <div ref={box}><dt>{name}</dt><dd>{value}</dd></div>;
}
