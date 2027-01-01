import { screen, waitFor } from "@testing-library/react";
import { act } from "react";
import { describe, expect, it, vi } from "vitest";
import { CodeStep, loginWay } from "../../src/auth/CodeStep";
import { interestPopup } from "../../src/InterestPopup";
import { Account } from "../../src/pages/Account";
import { Login, LoginDialog, LoginDone, ResetPassword } from "../../src/pages/Login";
import { afterLogin } from "../../src/store";
import { Refusal, asha, calls, changes, config, here, last, scooter, server, show, store } from "../help";

const sent = { "POST /auth/code": { testCode: null } };

describe("CodeStep", () => {
  it("sends a tidy contact, then passes on the code", async () => {
    server(sent);
    const confirm = vi.fn(async () => {});
    const { user } = show(<CodeStep way="either" send="Next" finish="Continue" confirm={confirm} />);
    expect(screen.getByRole<HTMLButtonElement>("button", { name: "Next" }).disabled).toBe(true);
    await user.type(screen.getByLabelText("Email or mobile number"), "+91 98765 43210");
    await user.click(screen.getByRole("button", { name: "Next" }));
    await user.type(await screen.findByLabelText("6-digit code"), "123456");
    await user.click(screen.getByRole("button", { name: "Continue" }));
    expect(last("POST", "/auth/code")!.body).toEqual({ contact: "9876543210" });
    expect(confirm).toHaveBeenCalledWith("9876543210", "123456");
  });
  it("keeps what was typed when the visitor wants to change it", async () => {
    server({ "POST /auth/code": { testCode: "123456" } });
    const { user } = show(<CodeStep way="email" send="Next" finish="Continue" confirm={async () => { throw new Error("Wrong code."); }} />);
    await user.type(screen.getByLabelText("Email"), "asha@example.com{Enter}");
    expect(await screen.findByText(/the code is always/)).toBeTruthy();
    await user.type(screen.getByLabelText("6-digit code"), "000000{Enter}");
    expect((await screen.findByRole("alert")).textContent).toBe("Wrong code.");
    await user.click(screen.getByRole("button", { name: "Change the email or get a new code" }));
    expect(screen.queryByRole("alert")).toBeNull();
    expect(screen.getByLabelText<HTMLInputElement>("Email").value).toBe("asha@example.com");
  });
  it("follows the admin's choice of login ways", () => {
    const way = (email: boolean, mobile: boolean) => loginWay({ ...config, loginWays: { email, mobile } });
    expect([way(true, true), way(true, false), way(false, true)]).toEqual(["either", "email", "mobile"]);
  });
});

describe("Login", () => {
  it("logs in with a code and goes to the last step", async () => {
    server({ ...sent, "POST /auth/verify": null });
    const { user } = show(<Login />, { at: "/login", path: "/login" });
    await user.type(await screen.findByLabelText("Email or mobile number"), "asha@example.com{Enter}");
    await user.type(await screen.findByLabelText("6-digit code"), "123456{Enter}");
    await waitFor(() => expect(here.pathname).toBe("/login/done"));
    expect(last("POST", "/auth/verify")!.body).toEqual({ contact: "asha@example.com", code: "123456" });
  });
  it("logs in with a password, and says when it is wrong", async () => {
    server({ "POST /auth/password": new Refusal(400, "They do not match.") });
    const { user } = show(<Login />, { at: "/login", path: "/login" });
    await user.type(await screen.findByLabelText("Email or mobile number"), "098765 43210");
    await user.click(screen.getByRole("button", { name: "Use password" }));
    await user.type(screen.getByLabelText("Password"), "green mango{Enter}");
    expect((await screen.findByRole("alert")).textContent).toBe("They do not match.");
    expect(last("POST", "/auth/password")!.body).toEqual({ contact: "9876543210", password: "green mango" });
    server({ "POST /auth/password": null });
    await user.click(screen.getByRole("button", { name: "Log in" }));
    await waitFor(() => expect(here.pathname).toBe("/login/done"));
  });
  it("offers Google only when it is set up, and explains when it failed", async () => {
    server({ "GET /config": { ...config, googleLogin: true } });
    show(<Login />, { at: "/login?error=google", path: "/login" });
    expect((await screen.findByRole("link", { name: "Continue with Google" })).getAttribute("href")).toBe("/oauth2/authorization/google");
    expect(screen.getByRole("alert").textContent).toContain("Google sign-in did not finish");
  });
  it("sends someone who is logged in straight on", async () => {
    server({ "GET /me": asha });
    show(<Login />, { at: "/login", path: "/login" });
    await waitFor(() => expect(here.pathname).toBe("/login/done"));
  });
});

describe("LoginDialog", () => {
  it("opens for a visitor, and forgets the plan when it is closed", async () => {
    const { user } = show(<LoginDialog />);
    await waitFor(() => expect(store.config && store.me === null).toBe(true));
    expect(screen.queryByRole("dialog")).toBeNull();
    await act(async () => store.askLogin("/checkout", 22));
    await user.click(await screen.findByRole("button", { name: "Close" }));
    expect(screen.queryByRole("dialog")).toBeNull();
    expect(afterLogin.take()).toEqual({ next: "/" });
  });
  it("never shows itself to someone who is logged in", async () => {
    server({ "GET /me": asha });
    show(<LoginDialog />);
    await waitFor(() => expect(store.me).toBeTruthy());
    await act(async () => store.askLogin("/checkout", 22));
    await waitFor(() => expect(here.pathname).toBe("/login/done"));
    expect(screen.queryByRole("dialog")).toBeNull();
  });
});

describe("LoginDone", () => {
  it("puts the chosen vehicle in the cart and goes to the plan", async () => {
    afterLogin.set("/checkout", 22);
    server({ "GET /me": asha, "GET /cart": [scooter], "PUT /cart/22": [scooter] });
    show(<LoginDone />, { at: "/login/done", path: "/login/done" });
    await waitFor(() => expect(here.pathname).toBe("/checkout"));
    expect(changes()).toEqual(["PUT /cart/22"]);
    expect(store.cart).toHaveLength(1);
    expect(interestPopup.due()).not.toBeNull();
  });
  it("goes on even when the vehicle has just been sold", async () => {
    afterLogin.set("/checkout", 22);
    server({ "GET /me": asha, "PUT /cart/22": new Refusal(409, "sold") });
    show(<LoginDone />, { at: "/login/done", path: "/login/done" });
    await waitFor(() => expect(here.pathname).toBe("/checkout"));
  });
});

it("ResetPassword saves the new password with the code", async () => {
  server({ ...sent, "POST /auth/verify": null });
  const { user } = show(<ResetPassword />, { at: "/reset", path: "/reset" });
  await user.type(await screen.findByLabelText(/New password/), "green mango");
  await user.type(screen.getByLabelText("Email or mobile number"), "asha@example.com{Enter}");
  await user.type(await screen.findByLabelText("6-digit code"), "123456{Enter}");
  await waitFor(() => expect(here.pathname).toBe("/login/done"));
  expect(last("POST", "/auth/verify")!.body).toEqual({ contact: "asha@example.com", code: "123456", password: "green mango" });
});

it("ResetPassword tells someone who is logged in that the email or number joins their account", async () => {
  server({ "GET /me": asha });
  const { user } = show(<ResetPassword />, { at: "/reset", path: "/reset" });
  expect(await screen.findByText(/is saved in this account/)).toBeTruthy();
  server({ ...sent, "GET /me": asha });
  await user.type(screen.getByLabelText(/New password/), "green mango");
  await user.type(screen.getByLabelText("Email or mobile number"), "asha@example.com{Enter}");
  expect(await screen.findByRole("button", { name: "Save password" })).toBeTruthy();
});

describe("Account", () => {
  const open = async (more = {}) => {
    server({ "GET /me": asha, ...more });
    const view = show(<Account />, { at: "/account", path: "/account" });
    await screen.findByRole("heading", { name: "My account" });
    return view;
  };
  it("saves a new name", async () => {
    const { user } = await open({ "PUT /account/name": null });
    await user.clear(screen.getByLabelText("Full name"));
    await user.type(screen.getByLabelText("Full name"), "Asha K{Enter}");
    expect(await screen.findByText("Saved.")).toBeTruthy();
    expect(last("PUT", "/account/name")!.body).toEqual({ name: "Asha K" });
  });
  it("changes the number only with a code", async () => {
    const { user } = await open({ ...sent, "PUT /account/contact": null });
    expect(screen.getByText("9876543210")).toBeTruthy();
    await user.click(screen.getByRole("button", { name: "Change mobile number" }));
    await user.type(screen.getByLabelText("Mobile number"), "9811111111{Enter}");
    expect(last("PUT", "/account/contact")).toBeUndefined();
    await user.type(await screen.findByLabelText("6-digit code"), "123456{Enter}");
    await waitFor(() => expect(last("PUT", "/account/contact")!.body).toEqual({ contact: "9811111111", code: "123456" }));
    await waitFor(() => expect(screen.queryByLabelText("6-digit code")).toBeNull());
  });
  it("logs out on the first page, without asking to log in again", async () => {
    const { user } = await open({ "POST /auth/logout": null });
    await user.click(screen.getByRole("button", { name: "Log out" }));
    await waitFor(() => expect(store.me).toBeNull());
    expect(here.pathname).toBe("/");
    expect(calls.at(-1)!.path).toBe("/auth/logout");
  });
  it("comes back here after a password change", async () => {
    const { user } = await open();
    await user.click(screen.getByRole("link", { name: "Set one" }));
    expect(here.pathname).toBe("/reset");
    expect(afterLogin.take().next).toBe("/account");
  });
});
