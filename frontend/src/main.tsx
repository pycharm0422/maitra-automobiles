import "@fontsource-variable/figtree";
import "./styles.css";
import "./motion.css";
import { StrictMode, Suspense, lazy, useEffect, type ReactNode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter, Link, Navigate, Outlet, Route, useLocation } from "react-router";
import { StoreProvider, afterLogin, useStore } from "./store";
import { Waiting, useTitle } from "./components";
import { Header } from "./Header";
import { Logo } from "./Logo";
import { useRipples, useSmoothScroll } from "./motion";
import { News } from "./News";
import { Pages } from "./Pages";
import { InterestPopup } from "./InterestPopup";
import { Home } from "./pages/Home";
import { VehiclePage } from "./pages/Vehicle";
import { Catalogue } from "./pages/Catalogue";
import { Account } from "./pages/Account";
import { Login, LoginDialog, LoginDone, ResetPassword } from "./pages/Login";
import { Cart } from "./pages/Cart";
import { CheckoutPage } from "./pages/Checkout";
import { BookingPage, Bookings } from "./pages/Bookings";
import { PayPage } from "./pages/Pay";
import { PayLinkPage } from "./pages/PayLink";
import { PolicyPage } from "./pages/Policies";

// Customers never download the dashboard.
const Admin = lazy(() => import("./admin/Admin"));

const LISTS = ["/", "/scooters", "/bikes"];

/** What every page has around it: the header, messages, windows and footer. Calls loadVehicles when a list of vehicles opens. */
function Layout() {
  const { config, loadVehicles, silent } = useStore();
  const { pathname } = useLocation();
  // Prices and stock are read again each time someone returns to a list.
  const list = LISTS.includes(pathname) ? pathname : "";
  useEffect(loadVehicles, [list, loadVehicles]);
  useSmoothScroll();
  useRipples();
  const business = config?.business;
  return (
    <>
      <a className="skip" href="#main">Skip to content</a>
      {config?.testStore && <p className="demo-strip">Test store. The vehicles are samples and no real money is taken.</p>}
      <News />
      <Header />
      {silent && <p className="silent-strip" role="status">The store is not answering yet. We will keep trying.</p>}
      <main id="main" className={pathname === "/" ? "full" : ""}><Outlet /></main>
      <InterestPopup />
      <LoginDialog />
      <footer>
        <div>
          <Logo />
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

/** Lets only logged-in people see a page, or only admins. Calls afterLogin.set, so that they come back here after the login page. */
function LoggedIn({ admin, children }: { admin?: boolean; children: ReactNode }) {
  const { me } = useStore();
  const { pathname } = useLocation();
  if (me === undefined) return <Waiting />;
  if (me === null) {
    // Someone who logs out is already on the way to another page.
    if (window.location.pathname !== pathname) return null;
    afterLogin.set(pathname);
    return <Navigate to="/login" replace />;
  }
  if (admin && !me.admin) return <NotFound />;
  return children;
}

/** The page for an address that does not exist. */
function NotFound() {
  useTitle("Page not found");
  return <section className="narrow"><h1>Page not found</h1><p>This page does not exist or has moved.</p><Link className="button" to="/">See all vehicles</Link></section>;
}

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <StoreProvider>
      <BrowserRouter>
        <Pages>
          <Route element={<Layout />}>
            <Route index element={<Home />} />
            <Route path="scooters" element={<Catalogue key="scooters" category="SCOOTER" />} />
            <Route path="bikes" element={<Catalogue key="bikes" category="MOTORCYCLE" />} />
            <Route path="vehicles/:id" element={<VehiclePage />} />
            <Route path="login" element={<Login />} />
            <Route path="login/done" element={<LoginDone />} />
            <Route path="register" element={<Navigate to="/login" replace />} />
            <Route path="reset" element={<ResetPassword />} />
            <Route path="account" element={<LoggedIn><Account /></LoggedIn>} />
            <Route path="cart" element={<LoggedIn><Cart /></LoggedIn>} />
            <Route path="checkout" element={<LoggedIn><CheckoutPage /></LoggedIn>} />
            <Route path="bookings" element={<LoggedIn><Bookings /></LoggedIn>} />
            <Route path="bookings/:number" element={<LoggedIn><BookingPage /></LoggedIn>} />
            <Route path="pay/:token" element={<PayPage />} />
            <Route path="pay-link/:token" element={<PayLinkPage />} />
            <Route path="pages/:page" element={<PolicyPage />} />
            <Route path="admin/:section?" element={<LoggedIn admin><Suspense fallback={<Waiting />}><Admin /></Suspense></LoggedIn>} />
            <Route path="*" element={<NotFound />} />
          </Route>
        </Pages>
      </BrowserRouter>
    </StoreProvider>
  </StrictMode>,
);
