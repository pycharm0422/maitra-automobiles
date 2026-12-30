import { useState, type FormEvent } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { api, get, message, type Vehicle } from "../api";
import { Field, Plate, Problem, VehiclePicture, Waiting, plateKind, useTitle } from "../components";
import { CATEGORIES, FUELS, GEARBOXES, fullName, kilometres, rupees } from "../format";
import { afterLogin, useLoad, useStore } from "../store";

/** The facts to show, leaving out any the vehicle does not have. */
function specs(v: Vehicle): [string, string | number][] {
  const all: [string, string | number | null | false][] = [
    ["Range", v.rangeKm && `${v.rangeKm} km`], ["Top speed", v.topSpeed && `${v.topSpeed} km/h`],
    ["Battery", v.batteryKwh && `${v.batteryKwh} kWh`], ["Full charge", v.chargeHours && `${v.chargeHours} hours`],
    ["Type", CATEGORIES[v.category]], ["Fuel", v.fuel !== "ELECTRIC" && FUELS[v.fuel]],
    ["Gearbox", v.fuel !== "ELECTRIC" && GEARBOXES[v.transmission]], ["Year", v.modelYear], ["Driven", kilometres(v)], ["Colour", v.colour],
  ];
  return all.filter((row): row is [string, string | number] => Boolean(row[1]));
}

export function VehiclePage() {
  const { id } = useParams();
  const { data: v, error } = useLoad(() => get<Vehicle>(`/vehicles/${id}`), id);
  const { me, cart, setCart } = useStore();
  const navigate = useNavigate();
  const [photo, setPhoto] = useState<number>();
  const [problem, setProblem] = useState("");
  const [busy, setBusy] = useState(false);
  useTitle(v ? fullName(v) : "Vehicle");

  if (error) return <section className="narrow"><h1>Scooter not available</h1><Problem>{error}</Problem><Link className="button" to="/">See all scooters</Link></section>;
  if (!v) return <Waiting />;
  const inCart = cart.some((c) => c.id === v.id);

  async function add() {
    if (!me) {
      afterLogin.set("/cart", v!.id);
      navigate("/login");
      return;
    }
    setBusy(true);
    setProblem("");
    try {
      setCart(await api<Vehicle[]>("PUT", `/cart/${v!.id}`));
      navigate("/cart");
    } catch (e) {
      setProblem(message(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <article className="vehicle">
      <div>
        <VehiclePicture key={photo} vehicle={v} imageId={photo ?? v.imageIds[0]} />
        {v.imageIds.length > 1 && <div className="thumbs">
          {v.imageIds.map((i, n) => <button key={i} aria-label={`Photo ${n + 1}`} aria-pressed={(photo ?? v.imageIds[0]) === i} onClick={() => setPhoto(i)}><img src={`/api/images/${i}`} alt="" /></button>)}
        </div>}
        <dl className="specs">{specs(v).map(([name, value]) => <div key={name}><dt>{name}</dt><dd>{value}</dd></div>)}</dl>
        {v.description && <p className="description">{v.description}</p>}
      </div>
      <aside>
        <Plate kind={plateKind(v)} large>{v.modelYear} {FUELS[v.fuel]}</Plate>
        <h1>{fullName(v)}</h1>
        <dl className="money">
          <div><dt>Full price</dt><dd>{rupees(v.price)}</dd></div>
          <div className="money-now"><dt>Pay now to book</dt><dd>{rupees(v.deposit)}</dd></div>
          <div><dt>Balance, paid to us directly</dt><dd>{rupees(v.price - v.deposit)}</dd></div>
        </dl>
        {v.stock > 0 ? <>
          <p className="stock">{v.stock === 1 ? "Only 1 available" : `${v.stock} available`}</p>
          {inCart ? <Link className="button wide" to="/cart">In your cart. Go to cart</Link>
            : <button className="button wide" onClick={add} disabled={busy}>Add to cart</button>}
        </> : <p className="stock sold">Booked out. Send an enquiry and we will tell you when one is available.</p>}
        <Problem>{problem}</Problem>
        <Enquiry vehicle={v} />
      </aside>
    </article>
  );
}

function Enquiry({ vehicle }: { vehicle: Vehicle }) {
  const { me } = useStore();
  const [state, setState] = useState<"closed" | "open" | "busy" | "sent">("closed");
  const [problem, setProblem] = useState("");

  async function send(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = Object.fromEntries(new FormData(e.currentTarget)) as Record<string, string>;
    setState("busy");
    setProblem("");
    try {
      await api("POST", "/enquiries", { ...f, email: f.email || null, vehicleId: vehicle.id });
      setState("sent");
    } catch (err) {
      setProblem(message(err));
      setState("open");
    }
  }

  if (state === "sent") return <p className="notice" role="status">Enquiry sent. We will call you back.</p>;
  if (state === "closed") return <button className="button quiet wide" onClick={() => setState("open")}>Ask a question first</button>;
  return (
    <form className="enquiry" onSubmit={send}>
      <h2>Ask about this scooter</h2>
      <Field label="Your name"><input name="name" autoComplete="name" defaultValue={me?.name} maxLength={120} required /></Field>
      <Field label="Mobile number"><input name="phone" type="tel" autoComplete="tel" required /></Field>
      <Field label="Email (optional)"><input name="email" type="email" autoComplete="email" defaultValue={me?.email} /></Field>
      <Field label="Your question"><textarea name="message" rows={3} maxLength={2000} required /></Field>
      <Problem>{problem}</Problem>
      <button className="button wide" disabled={state === "busy"}>Send enquiry</button>
    </form>
  );
}
