import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { api, get, message, untilAnswered, type Config, type Me, type Vehicle } from "./api";

interface Store {
  config: Config | null;
  loadConfig: () => Promise<void>;
  /** undefined while we are still asking the server. */
  me: Me | null | undefined;
  cart: Vehicle[];
  setCart: (v: Vehicle[]) => void;
  /** Everything on sale. Null until it has loaded. */
  vehicles: Vehicle[] | null;
  vehiclesError: string;
  loadVehicles: () => void;
  /** The login window is open. */
  askingLogin: boolean;
  /** Opens the login window, unless the visitor turns out to be logged in already. Then the visitor goes to "next", with the vehicle they chose in the cart. */
  askLogin: (next: string, vehicleId?: number) => void;
  closeLogin: () => void;
  /** The server does not answer at the moment. We keep asking. */
  silent: boolean;
  /** A short message on top of the page. It goes away by itself. */
  news: string;
  announce: (text: string) => void;
  refresh: () => Promise<void>;
  logout: () => Promise<void>;
}

const Context = createContext<Store>(null!);
/** Gives any component what the whole store shares, such as the visitor and the cart. */
export const useStore = () => useContext(Context);

/** Keeps what the whole store shares, and loads it when the website opens. */
export function StoreProvider({ children }: { children: ReactNode }) {
  const [config, setConfig] = useState<Config | null>(null);
  const [me, setMe] = useState<Me | null>();
  const [cart, setCart] = useState<Vehicle[]>([]);

  const [vehicles, setVehicles] = useState<Vehicle[] | null>(null);
  const [vehiclesError, setVehiclesError] = useState("");

  const [silent, setSilent] = useState(false);
  const [news, announce] = useState("");

  const loading = useRef(false);
  /** Reads the vehicles again. Calls untilAnswered, so a server that is still starting is asked again. */
  const loadVehicles = useCallback(() => {
    if (loading.current) return;
    loading.current = true;
    setVehiclesError("");
    untilAnswered(() => get<Vehicle[]>("/vehicles"), setSilent)
      .then(setVehicles, (e) => setVehiclesError(message(e))).finally(() => { loading.current = false; });
  }, []);
  /** Reads again who is logged in and what is in their cart. Calls untilAnswered. */
  const refresh = useCallback(async () => {
    const user = await untilAnswered(() => get<Me | null>("/me"), setSilent).catch(() => null);
    setCart(user ? await get<Vehicle[]>("/cart").catch(() => []) : []);
    setMe(user);
  }, []);
  /** Reads the store's settings again, such as the login ways and social pages. Calls untilAnswered. */
  const loadConfig = useCallback(() => untilAnswered(() => get<Config>("/config"), setSilent).then(setConfig, () => {}), []);

  const [askingLogin, setAskingLogin] = useState(false);
  /** Remembers where the visitor was going and opens the login window. Calls afterLogin.set and refresh first. */
  const askLogin = useCallback(async (next: string, vehicleId?: number) => {
    afterLogin.set(next, vehicleId);
    // The visitor may have logged in on another tab since this page was opened. A slow server must not delay the window.
    await Promise.race([refresh(), new Promise((r) => setTimeout(r, 1000))]);
    setAskingLogin(true);
  }, [refresh]);
  /** Closes the login window. */
  const closeLogin = useCallback(() => setAskingLogin(false), []);
  /** Ends the session on the server and forgets the visitor and the cart here. */
  const logout = useCallback(async () => {
    await api("POST", "/auth/logout");
    setMe(null);
    setCart([]);
  }, []);

  useEffect(() => {
    loadConfig();
    refresh();
  }, [loadConfig, refresh]);

  const value = useMemo(() => ({ config, loadConfig, me, cart, setCart, vehicles, vehiclesError, loadVehicles, askingLogin, askLogin, closeLogin, silent, news, announce, refresh, logout }),
    [config, loadConfig, me, cart, vehicles, vehiclesError, loadVehicles, askingLogin, askLogin, closeLogin, silent, news, refresh, logout]);
  return <Context value={value}>{children}</Context>;
}

/** Loads data for a page and keeps track of waiting and errors. */
export function useLoad<T>(load: () => Promise<T>, key: unknown = null) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState("");
  const [turn, setTurn] = useState(0);
  useEffect(() => {
    let current = true;
    setError("");
    load().then((d) => current && setData(d), (e) => current && setError(message(e)));
    return () => { current = false; };
  }, [key, turn]);
  return { data, error, setData, reload: () => setTurn((t) => t + 1) };
}

/** Runs one request at a time for a form, and keeps its error message. */
export function useWork() {
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState("");
  /** Does one piece of work, and keeps its error message for the form. */
  const run = useCallback(async (work: () => Promise<void>) => {
    setBusy(true);
    setProblem("");
    try {
      await work();
    } catch (e) {
      setProblem(message(e));
    }
    setBusy(false);
  }, []);
  return { busy, problem, setProblem, run };
}

/** Where to go after login, and the vehicle the visitor wanted. It outlives the trip to Google's page. */
export const afterLogin = {
  set(next: string, vehicleId?: number) {
    sessionStorage.setItem("after-login", JSON.stringify({ next, vehicleId }));
  },
  take(): { next: string; vehicleId?: number } {
    const saved = sessionStorage.getItem("after-login");
    sessionStorage.removeItem("after-login");
    return saved ? JSON.parse(saved) : { next: "/" };
  },
};
