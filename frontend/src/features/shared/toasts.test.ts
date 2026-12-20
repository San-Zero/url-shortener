import { afterEach, expect, test, vi } from "vitest";
import { dismissAllToasts, dismissToast, getToasts, showToast, subscribeToToasts } from "./toasts";

afterEach(() => {
  dismissAllToasts();
});

function messages(): string[] {
  return getToasts().map((toast) => toast.message);
}

test("shows messages in the order they came, newest last", () => {
  showToast("a", "first");
  showToast("b", "second");

  expect(messages()).toEqual(["first", "second"]);
});

test("replaces the message with the same key, moves it last and gives it a new id", () => {
  showToast("a", "first");
  showToast("b", "second");
  const oldId = getToasts()[0].id;

  showToast("a", "again");

  expect(messages()).toEqual(["second", "again"]);
  expect(getToasts()[1].id).not.toBe(oldId);
});

test("removes only the message with the given key", () => {
  showToast("a", "first");
  showToast("b", "second");

  dismissToast("a");

  expect(messages()).toEqual(["second"]);
});

test("tells subscribers about every change, and keeps the same snapshot when nothing changed", () => {
  const listener = vi.fn();
  const unsubscribe = subscribeToToasts(listener);
  showToast("a", "first");
  const snapshot = getToasts();

  dismissToast("unknown");

  expect(listener).toHaveBeenCalledTimes(1);
  expect(getToasts()).toBe(snapshot);
  unsubscribe();
  showToast("b", "second");
  expect(listener).toHaveBeenCalledTimes(1);
});
