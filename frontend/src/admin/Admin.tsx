import type { ComponentType } from "react";
import { NavLink, useParams } from "react-router";
import { useTitle } from "../components";
import { AdminBookings } from "./AdminBookings";
import { AdminVehicles } from "./AdminVehicles";
import { Carts } from "./Carts";
import { Customers } from "./Customers";
import { Enquiries } from "./Enquiries";
import { Overview } from "./Overview";
import { Payments } from "./Payments";
import { Requests } from "./requests/Requests";
import { Settings } from "./settings/Settings";

/** To add a dashboard section, write its component and add a line here. */
const SECTIONS: Record<string, [string, ComponentType]> = {
  overview: ["Overview", Overview], vehicles: ["Vehicles", AdminVehicles], bookings: ["Bookings", AdminBookings],
  requests: ["Payment requests", Requests],
  enquiries: ["Enquiries", Enquiries], carts: ["Carts", Carts], payments: ["Payments", Payments], customers: ["Customers", Customers],
  settings: ["Settings", Settings],
};

/** The dashboard. It shows the section that the address names, from the list above. */
export default function Admin() {
  const { section = "overview" } = useParams();
  const [title, Section] = SECTIONS[section] ?? SECTIONS.overview;
  useTitle(`${title}, admin`);
  return (
    <div className="admin">
      <nav aria-label="Admin">
        {Object.entries(SECTIONS).map(([key, [name]]) => <NavLink key={key} to={key === "overview" ? "/admin" : `/admin/${key}`} end>{name}</NavLink>)}
      </nav>
      <section><h1>{title}</h1><Section /></section>
    </div>
  );
}
