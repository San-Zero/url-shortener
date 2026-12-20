// @vitest-environment jsdom
import { cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, expect, test } from "vitest";
import { setTheme } from "./theme";
import { ThemeMenu } from "./ThemeMenu";

afterEach(() => {
  cleanup();
  setTheme("system");
  localStorage.clear();
});

test("names the current choice, and switches to the one picked from the menu", async () => {
  render(<ThemeMenu />);
  const user = userEvent.setup();

  await user.click(screen.getByRole("button", { name: "Theme: System" }));
  await user.click(await screen.findByRole("menuitemradio", { name: "Dark" }));

  expect(document.documentElement.classList.contains("dark")).toBe(true);
  expect(screen.getByRole("button", { name: "Theme: Dark" })).toBeTruthy();
});
