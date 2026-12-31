import { expect, it } from "vitest";
import { callable, date, dateTime, dial, fullName, kilometres, localPhone, number, rupees, summary, tidyContact } from "../src/format";
import { scooter } from "./help";

it("writes money and numbers the Indian way", () => {
  expect([rupees(5000), rupees(105000), number(12345678)]).toEqual(["₹5,000", "₹1,05,000", "1,23,45,678"]);
});
it("writes times in Indian time, wherever the visitor is", () => {
  expect(date("2026-12-31T19:00:00Z")).toBe("1 Jan 2027");
  expect(dateTime("2026-12-31T09:28:00Z")).toMatch(/^31 Dec, 2:58\spm$/i);
});
it.each([["+919876543210", "9876543210"], ["919876543210", "9876543210"], ["098765 43210", "9876543210"], ["98765-43210", "9876543210"], ["9198765432", "9198765432"],
  ["+91111111111", "111111111"], ["12345", "12345"], [" abc ", "abc"]])("shortens the number %s", (typed, short) => expect(localPhone(typed)).toBe(short));
it("tidies a number but leaves an email alone", () => {
  expect(tidyContact(" 91987654321x@Example.com ")).toBe("91987654321x@Example.com");
  expect(tidyContact("+91 98765 43210")).toBe("9876543210");
});
it("makes links to call, and never offers a made-up number", () => {
  expect(dial("098765 43210")).toBe("tel:+919876543210");
  expect(callable("+919876543210")).toBe("9876543210");
  expect([callable("+91111111111"), callable(null), callable()]).toEqual(["", "", ""]);
});
it("describes a vehicle in one line", () => {
  expect(fullName(scooter)).toBe("Ola S1 X");
  expect(summary(scooter)).toBe("242 km range, 125 km/h");
  expect(summary({ ...scooter, topSpeed: null })).toBe("242 km range");
  expect(summary({ ...scooter, rangeKm: null, kmDriven: 12000 })).toBe("Scooter, 12,000 km");
  expect(kilometres(scooter)).toBe("New");
});
