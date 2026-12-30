import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from "react";
import { api, get, message, type Config, type Me, type Vehicle } from "./api";

interface Store {
  config: Config | null;
  /** undefined while we are still asking the server. */
  me: Me | null | undefined;
  cart: Vehicle[];
  setCart: (v: Vehicle[]) => void;
  refresh: () => Promise<void>;
  logout: () => Promise<void>;
}

const Context = createContext<Store>(null!);
export const useStore = () => useContext(Context);

export function StoreProvider({ children }: { children: ReactNode }) {
  const [config, setConfig] = useState<Config | null>(null);
  const [me, setMe] = useState<Me | null>();
  const [cart, setCart] = useState<Vehicle[]>([]);

  const refresh = useCallback(async () => {
    const user = await get<Me | null>("/me").catch(() => null);
    setCart(user ? await get<Vehicle[]>("/cart").catch(() => []) : []);
    setMe(user);
  }, []);
  const logout = useCallback(async () => {
    await api("POST", "/auth/logout");
    setMe(null);
    setCart([]);
  }, []);

  useEffect(() => {
    get<Config>("/config").then(setConfig, () => {});
    refresh();
  }, [refresh]);

  const value = useMemo(() => ({ config, me, cart, setCart, refresh, logout }), [config, me, cart, refresh, logout]);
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
