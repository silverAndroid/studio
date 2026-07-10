import { describe, expect, it } from "vitest";
import { app } from "./app.js";

describe("orchestrator health", () => {
  it("reports healthy", async () => {
    const response = await app.request("/health");

    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toEqual({
      status: "healthy",
      service: "orchestrator",
    });
  });
});
