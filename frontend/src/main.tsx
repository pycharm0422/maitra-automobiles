import "@fontsource/rajdhani/latin-600.css";
import "@fontsource/rajdhani/latin-700.css";
import "@fontsource/mukta/latin-400.css";
import "@fontsource/mukta/latin-600.css";
import "./fonts/fonts.css";
import "./styles.css";
import { StrictMode, Suspense, lazy, useEffect, type ReactNode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter, Link, NavLink, Navigate, Outlet, Route, Routes, useLocation } from "react-router";
import { StoreProvider, afterLogin, useStore } from "./store";
import { Waiting, useTitle } from "./components";
import { Home } from "./pages/Home";
import { VehiclePage } from "./pages/Vehicle";
import { Login, LoginDone } from "./pages/Login";
import { Cart } from "./pages/Cart";
import { CheckoutPage } from "./pages/Checkout";
import { BookingPage, Bookings } from "./pages/Bookings";
import { PolicyPage } from "./pages/Policies";

// Customers never download the dashboard.
const Admin = lazy(() => import("./admin/Admin"));

function Layout() {
  const { config, me, cart, logout } = useStore();
  const { pathname } = useLocation();
  useEffect(() => { window.scrollTo(0, 0); }, [pathname]);
  const business = config?.business;
  return (
    <>
      <a className="skip" href="#main">Skip to content</a>
      {config?.demoPayments && <p className="demo-strip">Test store. Vehicles are samples and no real money is taken.</p>}
      <header className="top">
        <Link to="/" className="logo">Maitra <span>Automobiles</span></Link>
        <nav aria-label="Main">
          <NavLink to="/" end>Vehicles</NavLink>
          {me && <NavLink to="/bookings">My bookings</NavLink>}
          {me?.admin && <NavLink to="/admin">Admin</NavLink>}
          <NavLink to="/cart">Cart{cart.length > 0 && <b className="count" aria-label={`${cart.length} in cart`}>{cart.length}</b>}</NavLink>
          {me ? <button className="link" onClick={logout}>Log out</button> : me === null && <NavLink to="/login">Log in</NavLink>}
        </nav>
      </header>
      <main id="main"><Outlet /></main>
      <footer>
        <div>
          <strong>{business?.name ?? "Maitra Automobiles"}</strong>
          {business?.address && <p>{business.address}</p>}
          {business?.phone && <p><a href={`tel:${business.phone}`}>{business.phone}</a></p>}
          {business?.email && <p><a href={`mailto:${business.email}`}>{business.email}</a></p>}
        </div>
        <nav aria-label="Policies">
          <Link to="/pages/about">About us</Link><Link to="/pages/contact">Contact</Link><Link to="/pages/pricing">Pricing</Link>
          <Link to="/pages/delivery">Delivery</Link><Link to="/pages/refunds">Cancellation and refunds</Link>
          <Link to="/pages/terms">Terms</Link><Link to="/pages/privacy">Privacy</Link>
        </nav>
      </footer>
    </>
  );
}

function LoggedIn({ admin, children }: { admin?: boolean; children: ReactNode }) {
  const { me } = useStore();
  const { pathname } = useLocation();
  if (me === undefined) return <Waiting />;
  if (me === null) {
    afterLogin.set(pathname);
    return <Navigate to="/login" replace />;
  }
  if (admin && !me.admin) return <NotFound />;
  return children;
}

function NotFound() {
  useTitle("Page not found");
  return <section className="narrow"><h1>Page not found</h1><p>This page does not exist or has moved.</p><Link className="button" to="/">See all vehicles</Link></section>;
}

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <StoreProvider>
      <BrowserRouter>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<Home />} />
            <Route path="vehicles/:id" element={<VehiclePage />} />
            <Route path="login" element={<Login />} />
            <Route path="login/done" element={<LoginDone />} />
            <Route path="cart" element={<LoggedIn><Cart /></LoggedIn>} />
            <Route path="checkout" element={<LoggedIn><CheckoutPage /></LoggedIn>} />
            <Route path="bookings" element={<LoggedIn><Bookings /></LoggedIn>} />
            <Route path="bookings/:number" element={<LoggedIn><BookingPage /></LoggedIn>} />
            <Route path="pages/:page" element={<PolicyPage />} />
            <Route path="admin/:section?" element={<LoggedIn admin><Suspense fallback={<Waiting />}><Admin /></Suspense></LoggedIn>} />
            <Route path="*" element={<NotFound />} />
          </Route>
        </Routes>
      </BrowserRouter>
    </StoreProvider>
  </StrictMode>,
);
