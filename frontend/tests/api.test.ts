import { describe, expect, it, vi } from "vitest";
import { ApiError, api, get, message, untilAnswered } from "../src/api";
import { Refusal, calls, last, server } from "./help";

describe("api", () => {
  it("sends JSON with the token that the server gave", async () => {
    server({ "PUT /cart/22": [] });
    await api("PUT", "/cart/22", { a: 1 });
    expect(last("PUT", "/cart/22")).toMatchObject({ body: { a: 1 }, headers: { "X-XSRF-TOKEN": "token", "Content-Type": "application/json" } });
  });
  it("fetches a token first when there is none, and reads need none", async () => {
    document.cookie = "XSRF-TOKEN=; max-age=0";
    server({ "POST /auth/logout": null });
    await get("/cart");
    expect(calls).toHaveLength(1);
    await api("POST", "/auth/logout");
    expect(calls.map((c) => c.path)).toEqual(["/cart", "/config", "/auth/logout"]);
  });
  it("sends a file as it is", async () => {
    server({ "POST /x": null });
    await api("POST", "/x", new FormData());
    expect(last("POST", "/x")!.headers).not.toHaveProperty("Content-Type");
  });
  it("gives null for an empty answer", async () => expect(await get("/me")).toBeNull());
  it.each([
    [new Refusal(400, "Enter your name."), "Enter your name.", 400], [new Refusal(401), "Please log in again.", 401],
    [new Refusal(500), "Something went wrong. Please try again.", 500], [new Refusal(0), "We could not reach the store. Check your connection and try again.", 0],
  ])("explains a refusal", async (refusal, text, status) => {
    server({ "GET /x": refusal });
    const e = await get("/x").catch((x: unknown) => x) as ApiError;
    expect(e).toBeInstanceOf(ApiError);
    expect([e.message, e.status]).toEqual([text, status]);
  });
  it("has a message for anything that is thrown", () => {
    expect(message(new Error("a"))).toBe("a");
    expect(message("odd")).toContain("Something went wrong");
  });
});

describe("untilAnswered", () => {
  it("asks again while the server is down, and says when it is back", async () => {
    vi.useFakeTimers();
    const silent = vi.fn();
    const ask = vi.fn().mockRejectedValueOnce(new ApiError(0, "")).mockRejectedValueOnce(new ApiError(503, "")).mockResolvedValue("ok");
    const answer = untilAnswered(ask, silent);
    await vi.advanceTimersByTimeAsync(1000 + 1500);
    expect(await answer).toBe("ok");
    expect(silent.mock.calls).toEqual([[true], [true], [false]]);
  });
  it("passes on a clear no", async () => {
    await expect(untilAnswered(() => Promise.reject(new ApiError(404, "gone")), () => {})).rejects.toThrow("gone");
  });
});
