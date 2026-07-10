import { describe, expect, it } from "vitest";
import {
  FakeGitServer,
  GiteaProvider,
  GitHubProvider,
} from "./git-provider.js";
import { FakeLinearServer, LinearClient } from "./linear.js";

const issue = (id: string) => ({
  id,
  identifier: `FOR-${id}`,
  title: "Build app",
  description: null,
  url: `https://linear.invalid/${id}`,
  createdAt: "2026-01-01T00:00:00.000Z",
  updatedAt: "2026-01-01T00:00:00.000Z",
  state: { id: "state", name: "Todo" },
  labels: { nodes: [{ name: "z" }, { name: "a" }] },
  relations: {
    nodes: [{ type: "blockedBy", relatedIssue: { id: "blocker" } }],
  },
});

describe("Linear provider", () => {
  it("retries rate limits, paginates and normalizes", async () => {
    const server = new FakeLinearServer();
    server.enqueue({ retryAfterMs: 10 });
    server.enqueue({
      data: {
        issues: {
          nodes: [issue("1")],
          pageInfo: { hasNextPage: true, endCursor: "next" },
        },
      },
    });
    server.enqueue({
      data: {
        issues: { nodes: [issue("2")], pageInfo: { hasNextPage: false } },
      },
    });
    const waits: number[] = [];
    const client = new LinearClient(server, {
      sleep: async (milliseconds) => {
        waits.push(milliseconds);
      },
    });
    const issues = await client.listIssues("team");
    expect(issues.map(({ externalId }) => externalId)).toEqual(["1", "2"]);
    expect(issues[0]?.labels).toEqual(["a", "z"]);
    expect(issues[0]?.blockedByExternalIds).toEqual(["blocker"]);
    expect(waits).toEqual([10]);
    expect(server.requests[2]?.variables.after).toBe("next");
    expect(server.requests[1]?.variables).toEqual({
      teamId: "team",
      first: 50,
      after: null,
    });
    expect(server.requests[1]?.query).toContain(
      "filter: { team: { id: { eq: $teamId } } }",
    );
    for (const field of [
      "identifier",
      "title",
      "description",
      "url",
      "createdAt",
      "updatedAt",
      "state { id name }",
      "labels { nodes { name } }",
      "relations { nodes { type relatedIssue { id } } }",
      "customFields",
    ])
      expect(server.requests[1]?.query).toContain(field);
  });

  it("bounds issue pagination", async () => {
    const server = new FakeLinearServer();
    server.enqueue({
      data: {
        issues: {
          nodes: [issue("1")],
          pageInfo: { hasNextPage: true, endCursor: "next" },
        },
      },
    });
    await expect(
      new LinearClient(server, { maxPages: 1 }).listIssues("team"),
    ).rejects.toThrow("page limit");
  });

  it("previews and applies setup only with matching fingerprint", async () => {
    const server = new FakeLinearServer();
    const client = new LinearClient(server);
    const preview = await client.previewSetup([]);
    expect(preview.operations).toHaveLength(3);
    await expect(client.applySetup(preview, "0".repeat(64))).rejects.toThrow(
      "SETUP_PREVIEW_CHANGED",
    );
    for (const _operation of preview.operations)
      server.enqueue({ data: { forgeSetup: { success: true } } });
    await client.applySetup(preview, preview.fingerprint);
    expect(server.requests).toHaveLength(3);
    expect(
      server.requests.every(({ query }) => query.includes("customFieldCreate")),
    ).toBe(true);

    const existing = [
      {
        id: "field-kind",
        name: "Forge Repository Kind",
        type: "singleSelect",
        options: ["New"],
      },
      { id: "field-repository", name: "Forge Repository", type: "number" },
      {
        id: "field-stack",
        name: "Forge Stack",
        type: "singleSelect",
        options: [
          "TanStack Start",
          "Android",
          "iOS",
          "KMP",
          "Ktor",
          "Cloudflare Workers",
        ],
      },
    ];
    const updatePreview = await client.previewSetup(existing);
    for (const _operation of updatePreview.operations)
      server.enqueue({ data: { customFieldUpdate: { success: true } } });
    await client.applySetup(updatePreview, updatePreview.fingerprint);
    const updates = server.requests.slice(3);
    expect(
      updates.every(({ query }) => query.includes("customFieldUpdate")),
    ).toBe(true);
    expect(updates.map(({ variables }) => variables.id)).toEqual([
      "field-kind",
      "field-repository",
    ]);
  });

  it("uses Linear commentCreate and issueUpdate inputs", async () => {
    const server = new FakeLinearServer();
    server.enqueue({ data: { commentCreate: { comment: { id: "comment" } } } });
    server.enqueue({ data: { issueUpdate: { success: true } } });
    const client = new LinearClient(server);
    await expect(client.comment("issue", "body")).resolves.toBe("comment");
    await client.transition("issue", "state");
    expect(server.requests[0]?.query).toContain(
      "commentCreate(input: { issueId: $issueId, body: $body })",
    );
    expect(server.requests[1]?.query).toContain(
      "issueUpdate(id: $issueId, input: { stateId: $stateId })",
    );
  });
});

describe("Git providers", () => {
  it("creates private GitHub repositories and resolves collisions", async () => {
    const server = new FakeGitServer();
    server.reserve("forge", "my-app");
    const provider = new GitHubProvider(server, "secret");
    const repository = await provider.createRepository({
      owner: "forge",
      name: "My App",
    });
    expect(repository.name).toBe("my-app-2");
    expect(repository.private).toBe(true);
    expect(server.requests[0]?.init.headers).toMatchObject({
      authorization: "Bearer secret",
    });
  });

  it("uses isolated Gitea credentials", async () => {
    const server = new FakeGitServer();
    const provider = new GiteaProvider(server, "gitea-secret");
    await provider.createRepository({
      owner: "forge",
      name: "App",
      private: false,
    });
    expect(server.requests[0]?.path).toBe("/api/v1/orgs/forge/repos");
    expect(server.requests[0]?.init.headers).toMatchObject({
      authorization: "token gitea-secret",
    });
  });
});
