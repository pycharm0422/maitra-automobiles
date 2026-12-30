import { useNavigate } from "react-router";
import { api, type Vehicle } from "./api";
import { afterLogin, useStore, useWork } from "./store";

/** "Buy now": puts the vehicle in the cart and opens the booking form, asking the visitor to log in first if needed. */
export function useBuy() {
  const { me, setCart } = useStore();
  const navigate = useNavigate();
  const { busy, problem, run } = useWork();
  const buy = (v: Vehicle) => {
    if (!me) {
      afterLogin.set("/checkout", v.id);
      navigate("/login");
      return;
    }
    run(async () => {
      setCart(await api<Vehicle[]>("PUT", `/cart/${v.id}`));
      navigate("/checkout");
    });
  };
  return { buy, busy, problem };
}
