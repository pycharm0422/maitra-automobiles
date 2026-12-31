import { useNavigate } from "react-router";
import { api, type Vehicle } from "./api";
import { useStore, useWork } from "./store";

/** "Buy now": puts the vehicle in the cart and opens the booking form, asking the visitor to log in first if needed. */
export function useBuy() {
  const { me, setCart, askLogin } = useStore();
  const navigate = useNavigate();
  const { busy, problem, run } = useWork();
  /** Puts the vehicle in the cart and opens the booking form. Calls askLogin instead when nobody is logged in. */
  const buy = (v: Vehicle) => {
    if (!me) {
      askLogin("/checkout", v.id);
      return;
    }
    run(async () => {
      setCart(await api<Vehicle[]>("PUT", `/cart/${v.id}`));
      navigate("/checkout");
    });
  };
  return { buy, busy, problem };
}
