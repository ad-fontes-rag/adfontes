import { render, screen } from "@testing-library/react";
import { expect, test } from "vitest";
import App from "@/App";

test("displays the product heading", () => {
  render(<App />);
  expect(screen.getByRole("heading", { level: 1 }).textContent).toBe(
    "Ad Fontes",
  );
});
