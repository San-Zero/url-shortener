// @vitest-environment jsdom
import { act, cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, test } from "vitest";
import { dismissAllToasts, showToast } from "./toasts";
import { Toasts } from "./Toasts";

afterEach(() => {
  cleanup();
  dismissAllToasts();
});

test("shows each message as an alert, and removes it with Dismiss", async () => {
  render(<Toasts />);
  act(() => {
    showToast("a", "first");
    showToast("b", "second");
  });

  expect(
    screen.getAllByRole("alert").map((alert) => alert.querySelector("p")?.textContent),
  ).toEqual(["first", "second"]);
  await userEvent.click(screen.getAllByRole("button", { name: "Dismiss" })[0]);

  expect(
    screen.getAllByRole("alert").map((alert) => alert.querySelector("p")?.textContent),
  ).toEqual(["second"]);
});

test("puts a repeated message into a new element, so a screen reader announces it again", () => {
  render(<Toasts />);
  act(() => showToast("a", "failed"));
  const first = screen.getByRole("alert");

  act(() => showToast("a", "failed"));

  expect(screen.getByRole("alert")).not.toBe(first);
});

test("shows message text as text, never as HTML", () => {
  render(<Toasts />);
  act(() => showToast("a", "<img src=x onerror=alert(1)>"));

  expect(screen.getByRole("alert").querySelector("img")).toBeNull();
  expect(screen.getByRole("alert").querySelector("p")?.textContent).toBe(
    "<img src=x onerror=alert(1)>",
  );
});
