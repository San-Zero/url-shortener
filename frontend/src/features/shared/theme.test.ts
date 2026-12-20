// @vitest-environment jsdom
import { afterEach, describe, expect, test, vi } from "vitest";

// The module reads the stored choice when it loads, so each test imports a fresh copy.
async function loadTheme() {
  vi.resetModules();
  return import("./theme");
}

// jsdom has no matchMedia: this stands in for the system setting, and lets a test switch it.
function stubSystem(dark: boolean) {
  const listeners: (() => void)[] = [];
  const query = {
    get matches() {
      return dark;
    },
    addEventListener: (_type: string, listener: () => void) => listeners.push(listener),
  };
  vi.stubGlobal("matchMedia", () => query);
  return {
    switchTo(next: boolean) {
      dark = next;
      listeners.forEach((listener) => listener());
    },
  };
}

function isDark(): boolean {
  return document.documentElement.classList.contains("dark");
}

afterEach(() => {
  localStorage.clear();
  document.documentElement.classList.remove("dark");
  vi.unstubAllGlobals();
});

describe("the stored choice", () => {
  test("is system when nothing is stored", async () => {
    const theme = await loadTheme();
    expect(theme.getTheme()).toBe("system");
  });

  test("is read back after a reload", async () => {
    localStorage.setItem("theme", "dark");
    const theme = await loadTheme();
    expect(theme.getTheme()).toBe("dark");
  });

  test("falls back to system for a value it does not know", async () => {
    localStorage.setItem("theme", "purple");
    const theme = await loadTheme();
    expect(theme.getTheme()).toBe("system");
  });
});

describe("setTheme", () => {
  test("dark and light set the class and are stored; system removes the stored value", async () => {
    stubSystem(false);
    const theme = await loadTheme();

    theme.setTheme("dark");
    expect(isDark()).toBe(true);
    expect(localStorage.getItem("theme")).toBe("dark");

    theme.setTheme("light");
    expect(isDark()).toBe(false);
    expect(localStorage.getItem("theme")).toBe("light");

    theme.setTheme("system");
    expect(localStorage.getItem("theme")).toBeNull();
  });

  test("system follows the system setting", async () => {
    stubSystem(true);
    const theme = await loadTheme();

    theme.setTheme("system");

    expect(isDark()).toBe(true);
  });

  test("tells subscribers", async () => {
    const theme = await loadTheme();
    const listener = vi.fn();
    theme.subscribeToTheme(listener);

    theme.setTheme("dark");

    expect(listener).toHaveBeenCalledTimes(1);
  });
});

describe("followSystemTheme", () => {
  test("switches with the system while the choice is system", async () => {
    const system = stubSystem(false);
    const theme = await loadTheme();
    theme.followSystemTheme();
    theme.setTheme("system");

    system.switchTo(true);

    expect(isDark()).toBe(true);
  });

  test("leaves an explicit choice alone when the system switches", async () => {
    const system = stubSystem(false);
    const theme = await loadTheme();
    theme.followSystemTheme();
    theme.setTheme("light");

    system.switchTo(true);

    expect(isDark()).toBe(false);
  });
});
