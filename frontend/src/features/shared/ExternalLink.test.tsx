// @vitest-environment jsdom
import { cleanup, render, screen } from "@testing-library/react";
import { afterEach, expect, test } from "vitest";
import { ExternalLink } from "./ExternalLink";

afterEach(cleanup);

test.each(["https://example.com/a?b=c", "HTTP://EXAMPLE.COM"])(
  "links to %s in a new tab",
  (url) => {
    render(<ExternalLink url={url} />);

    const link = screen.getByRole("link");
    expect(link.getAttribute("href")).toBe(url);
    expect(link.getAttribute("target")).toBe("_blank");
    expect(link.getAttribute("rel")).toBe("noopener noreferrer");
  },
);

test.each([
  "data:text/html,<script>alert(1)</script>",
  "javascript:alert(1)",
  " JavaScript:alert(1)",
  "ftp://example.com/file",
  "/relative/path",
])("shows %j as text, never as a link", (url) => {
  const { container } = render(<ExternalLink url={url} />);

  expect(screen.queryByRole("link")).toBeNull();
  expect(container.textContent).toBe(url);
});

test("shows markup in a URL as text: no element is created from it", () => {
  const url = "https://evil.example/<img src=x onerror=alert(1)>";
  const { container } = render(<ExternalLink url={url} />);

  expect(container.querySelector("img")).toBeNull();
  expect(screen.getByRole("link").textContent).toBe(url);
});

test("shows a label in place of the URL, still linking to the whole URL", () => {
  render(<ExternalLink url="https://example.com/abc" label="example.com/abc" />);

  const link = screen.getByRole("link", { name: "example.com/abc" });
  expect(link.getAttribute("href")).toBe("https://example.com/abc");
});
