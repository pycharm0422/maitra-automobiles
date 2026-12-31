import { act, renderHook, waitFor } from "@testing-library/react";
import { expect, it, vi } from "vitest";
import { afterLogin, useLoad, useWork } from "../src/store";
import { Refusal, asha, calls, scooter, server, show, store } from "./help";

it("loads the visitor, their cart, the vehicles and the settings", async () => {
  server({ "GET /me": asha, "GET /cart": [scooter] });
  show(null);
  expect(store.me).toBeUndefined();
  await waitFor(() => expect(store.me).toEqual(asha));
  expect(store.cart).toHaveLength(1);
  expect(store.vehicles).toHaveLength(2);
  expect(store.config?.business.name).toBe("Maitra Automobiles");
});
it("does not ask for a visitor's cart", async () => {
  show(null);
  await waitFor(() => expect(store.me).toBeNull());
  expect(calls.map((c) => c.path)).not.toContain("/cart");
});
it("keeps the visitor logged in when only the cart fails", async () => {
  server({ "GET /me": asha, "GET /cart": new Refusal(500) });
  show(null);
  await waitFor(() => expect(store.me).toEqual(asha));
  expect(store.cart).toEqual([]);
});
it("says when the server is silent and keeps asking", async () => {
  server({ "GET /config": new Refusal(0), "GET /me": new Refusal(0), "GET /vehicles": new Refusal(0) });
  show(null);
  await waitFor(() => expect(store.silent).toBe(true));
  server({});
  await waitFor(() => expect(store.config).not.toBeNull(), { timeout: 2000 });
  expect(store.silent).toBe(false);
});
it("shows why the vehicles are missing", async () => {
  server({ "GET /vehicles": new Refusal(400, "No vehicles.") });
  show(null);
  await waitFor(() => expect(store.vehiclesError).toBe("No vehicles."));
});
it("logs out on the server and forgets the cart", async () => {
  server({ "GET /me": asha, "GET /cart": [scooter], "POST /auth/logout": null });
  show(null);
  await waitFor(() => expect(store.me).toEqual(asha));
  await act(() => store.logout());
  expect([store.me, store.cart]).toEqual([null, []]);
});
it("opens the login window within a second, even when the server is slow", async () => {
  show(null);
  await waitFor(() => expect(store.me).toBeNull());
  vi.useFakeTimers();
  server({ "GET /me": () => new Promise(() => {}) });
  act(() => { store.askLogin("/checkout", 22); });
  await act(() => vi.advanceTimersByTimeAsync(1000));
  expect(store.askingLogin).toBe(true);
  expect(afterLogin.take()).toEqual({ next: "/checkout", vehicleId: 22 });
  act(() => store.closeLogin());
  expect(store.askingLogin).toBe(false);
});
it("remembers where to go after login only once", () => {
  afterLogin.set("/cart");
  expect(afterLogin.take()).toEqual({ next: "/cart" });
  expect(afterLogin.take()).toEqual({ next: "/" });
});
it("useLoad ignores a slow answer for a page that has changed", async () => {
  const slow = Promise.withResolvers<string>();
  const { result, rerender } = renderHook(({ id }) => useLoad(() => (id === "a" ? slow.promise : Promise.resolve("B")), id), { initialProps: { id: "a" } });
  rerender({ id: "b" });
  await waitFor(() => expect(result.current.data).toBe("B"));
  await act(async () => slow.resolve("A"));
  expect(result.current.data).toBe("B");
});
it("useLoad keeps the error until it is asked again", async () => {
  const load = vi.fn().mockRejectedValueOnce(new Error("no")).mockResolvedValue("ok");
  const { result } = renderHook(() => useLoad(load));
  await waitFor(() => expect(result.current.error).toBe("no"));
  act(() => result.current.reload());
  await waitFor(() => expect(result.current).toMatchObject({ data: "ok", error: "" }));
});
it("useWork is busy while it works, and keeps the error", async () => {
  const { result } = renderHook(() => useWork());
  const work = Promise.withResolvers<void>();
  act(() => { result.current.run(() => work.promise); });
  expect(result.current.busy).toBe(true);
  await act(async () => work.reject(new Error("no")));
  expect(result.current).toMatchObject({ busy: false, problem: "no" });
});
