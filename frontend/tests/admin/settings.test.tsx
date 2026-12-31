import { screen, waitFor } from "@testing-library/react";
import { expect, it } from "vitest";
import { Settings } from "../../src/admin/settings/Settings";
import { Refusal, boss, calls, changes, config, last, server, show, store } from "../help";

const settings = { adminPhone: "+919000000001", loginWays: "BOTH" };
const noGmail = { address: "", fromDashboard: false, otherwise: "" };
/** Opens the Settings page. */
const open = (answers = {}) => { server({ "GET /me": boss, "GET /admin/settings": settings, "GET /admin/settings/email": noGmail, ...answers }); return show(<Settings />); };

it("saves the login choice at once and reads the store's settings again", async () => {
  const { user } = open({ "PUT /admin/settings/login-ways": { ...settings, loginWays: "EMAIL" } });
  await user.click(await screen.findByLabelText("Email only"));
  expect(await screen.findByText("Saved. The login window has changed.")).toBeTruthy();
  expect(screen.getByLabelText<HTMLInputElement>("Email only").checked).toBe(true);
  expect(last("PUT", "/admin/settings/login-ways")!.body).toEqual({ loginWays: "EMAIL" });
  expect(calls.filter((c) => c.path === "/config")).toHaveLength(2);
});
it("keeps the old choice when the server refuses", async () => {
  const { user } = open({ "PUT /admin/settings/login-ways": new Refusal(400, "Connect an SMS company first.") });
  await user.click(await screen.findByLabelText("Mobile number only"));
  expect((await screen.findByRole("alert")).textContent).toBe("Connect an SMS company first.");
  expect(screen.getByLabelText<HTMLInputElement>("Email or mobile number").checked).toBe(true);
});
it("tests a Gmail account, shows it, and can stop using it", async () => {
  const { user } = open({ "PUT /admin/settings/email": { address: "store@gmail.com", fromDashboard: true, otherwise: "" }, "DELETE /admin/settings/email": noGmail });
  expect(await screen.findByText("Not set. The store cannot send email yet.")).toBeTruthy();
  await user.click(screen.getByRole("button", { name: "Change Gmail account" }));
  await user.type(screen.getByLabelText("Gmail address"), "store@gmail.com");
  await user.click(screen.getByRole("button", { name: "Test and save" }));
  expect(changes()).toEqual([]);
  await user.type(screen.getByLabelText(/App password/), "abcd efgh ijkl mnop{Enter}");
  expect(await screen.findByText(/We sent a test email to store@gmail.com/)).toBeTruthy();
  expect(last("PUT", "/admin/settings/email")!.body).toEqual({ address: "store@gmail.com", appPassword: "abcd efgh ijkl mnop" });
  await user.click(screen.getByRole("button", { name: "Stop using this account" }));
  expect(await screen.findByText("Removed.")).toBeTruthy();
});
it("keeps the Gmail form open when the account is refused", async () => {
  const { user } = open({ "GET /admin/settings/email": { address: "store@gmail.com", fromDashboard: true, otherwise: "" }, "PUT /admin/settings/email": new Refusal(400, "Gmail did not accept this.") });
  await user.click(await screen.findByRole("button", { name: "Change Gmail account" }));
  await user.click(screen.getByRole("button", { name: "Test and save" }));
  expect((await screen.findByRole("alert")).textContent).toBe("Gmail did not accept this.");
  expect(screen.getByLabelText("Gmail address")).toBeTruthy();
});
it("saves only the social pages that have a link, with Facebook and Instagram first", async () => {
  const { user } = open({ "GET /config": { ...config, links: [{ name: "YouTube", url: "https://youtube.com/x" }, { name: "Instagram", url: "https://instagram.com/x" }] }, "PUT /admin/settings/links": [] });
  await screen.findByLabelText("Link of Facebook");
  expect([1, 2, 3].map((n) => screen.getByLabelText<HTMLInputElement>(`Name of page ${n}`).value)).toEqual(["Facebook", "Instagram", "YouTube"]);
  await user.click(screen.getByRole("button", { name: "Remove YouTube" }));
  await user.click(screen.getByRole("button", { name: "Add another page" }));
  await user.type(screen.getByLabelText("Name of page 3"), "X");
  await user.type(screen.getByLabelText("Link of X"), "x.com/maitra");
  await user.click(screen.getByRole("button", { name: "Save social pages" }));
  expect(await screen.findByText("Saved. The contact page shows them now.")).toBeTruthy();
  expect(last("PUT", "/admin/settings/links")!.body).toEqual({ links: [{ name: "Instagram", url: "https://instagram.com/x" }, { name: "X", url: "x.com/maitra" }] });
});
it("changes the admin number with a code from the new number", async () => {
  const { user } = open({ "POST /auth/code": { testCode: null }, "PUT /admin/settings/admin-phone": { ...settings, adminPhone: "+919811111111" } });
  await user.click(await screen.findByRole("button", { name: "Change" }));
  await user.type(screen.getByLabelText("Mobile number"), "9811111111{Enter}");
  await user.type(await screen.findByLabelText("6-digit code"), "123456{Enter}");
  expect(await screen.findByText("Saved. Use the new number the next time you log in.")).toBeTruthy();
  expect(screen.getByText("9811111111")).toBeTruthy();
  expect(last("PUT", "/admin/settings/admin-phone")!.body).toEqual({ contact: "9811111111", code: "123456" });
});
it("needs an SMS company to change the admin number", async () => {
  open({ "GET /config": { ...config, mobileCodes: false } });
  expect(await screen.findByText(/first connect an SMS company/)).toBeTruthy();
  await waitFor(() => expect(store.config).not.toBeNull());
  expect(screen.queryByRole("button", { name: "Change" })).toBeNull();
});
it("says why the settings are missing", async () => {
  open({ "GET /admin/settings": new Refusal(403, "Only for admins.") });
  expect((await screen.findByRole("alert")).textContent).toBe("Only for admins.");
});
