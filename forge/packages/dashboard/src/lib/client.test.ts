import { afterEach, describe, expect, it, vi } from "vitest";
import { api } from "./client.js";
import { issue, run } from "./fixtures.js";

afterEach(() => vi.unstubAllGlobals());

describe("dashboard API client", () => {
  it("loads persisted issue pages through the same-origin proxy", async () => {
    const fetchMock = vi.fn(async () =>
      Response.json({ items: [issue], nextCursor: null }),
    );
    vi.stubGlobal("fetch", fetchMock);
    await expect(api.issues()).resolves.toEqual({
      items: [issue],
      nextCursor: null,
    });
    expect(fetchMock).toHaveBeenCalledWith(
      "/api/issues",
      expect.objectContaining({ headers: expect.any(Object) }),
    );
  });

  it("validates run control responses", async () => {
    const fetchMock = vi.fn(async () =>
      Response.json({ run: { ...run, state: "stopping" }, accepted: true }),
    );
    vi.stubGlobal("fetch", fetchMock);
    await expect(
      api.controlRun(run.id, {
        action: "stop",
        expectedState: run.state,
        idempotencyKey: "10000000-0000-4000-8000-000000000001",
      }),
    ).resolves.toMatchObject({ run: { state: "stopping" }, accepted: true });
    expect(fetchMock).toHaveBeenCalledWith(
      `/api/runs/${run.id}/control`,
      expect.objectContaining({ method: "POST" }),
    );
  });
});
