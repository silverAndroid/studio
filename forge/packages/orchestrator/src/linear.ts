import { createHash } from "node:crypto";

export interface LinearTransport {
  request<T>(
    query: string,
    variables: Record<string, unknown>,
  ): Promise<{
    data?: T;
    errors?: Array<{ message: string }>;
    retryAfterMs?: number;
  }>;
}

export interface LinearIssueNode {
  id: string;
  identifier: string;
  title: string;
  description?: string | null;
  url: string;
  createdAt: string;
  updatedAt: string;
  state: { id: string; name: string };
  labels?: { nodes: Array<{ name: string }> };
  relations?: { nodes: Array<{ type: string; relatedIssue: { id: string } }> };
  customFields?: Record<string, unknown>;
}

export interface NormalizedLinearIssue {
  externalId: string;
  identifier: string;
  title: string;
  description: string;
  state: string;
  stateId: string;
  labels: string[];
  blockedByExternalIds: string[];
  customFields: Record<string, unknown>;
  url: string;
  createdAt: string;
  updatedAt: string;
}

export interface LinearSetupOperation {
  kind: "create_field" | "update_field" | "create_option";
  resource: string;
  fieldId?: string;
  before?: unknown;
  after: unknown;
}

export interface LinearSetupPreview {
  operations: LinearSetupOperation[];
  warnings: string[];
  fingerprint: string;
}

const sleep = (milliseconds: number): Promise<void> =>
  new Promise((resolve) => setTimeout(resolve, milliseconds));

export class LinearClient {
  constructor(
    private readonly transport: LinearTransport,
    private readonly options: {
      maxRetries?: number;
      maxPages?: number;
      pageSize?: number;
      sleep?: (milliseconds: number) => Promise<void>;
    } = {},
  ) {}

  private async query<T>(
    query: string,
    variables: Record<string, unknown>,
  ): Promise<T> {
    const maxRetries = this.options.maxRetries ?? 3;
    for (let attempt = 0; ; attempt += 1) {
      const result = await this.transport.request<T>(query, variables);
      if (result.retryAfterMs !== undefined) {
        if (attempt >= maxRetries)
          throw new Error("Linear rate limit retry budget exhausted");
        await (this.options.sleep ?? sleep)(Math.max(0, result.retryAfterMs));
        continue;
      }
      if (result.errors?.length)
        throw new Error(
          `Linear: ${result.errors.map((error) => error.message).join("; ")}`,
        );
      if (result.data === undefined) throw new Error("Linear returned no data");
      return result.data;
    }
  }

  async listIssues(teamId: string): Promise<NormalizedLinearIssue[]> {
    const issues: NormalizedLinearIssue[] = [];
    const first = Math.min(250, Math.max(1, this.options.pageSize ?? 50));
    const maxPages = Math.max(1, this.options.maxPages ?? 100);
    let after: string | null = null;
    for (let page = 0; page < maxPages; page += 1) {
      const data: {
        issues: {
          nodes: LinearIssueNode[];
          pageInfo: { hasNextPage: boolean; endCursor?: string | null };
        };
      } = await this.query(
        `query ForgeIssues($teamId: ID!, $first: Int!, $after: String) {
          issues(
            first: $first
            after: $after
            filter: { team: { id: { eq: $teamId } } }
          ) {
            nodes {
              id
              identifier
              title
              description
              url
              createdAt
              updatedAt
              state { id name }
              labels { nodes { name } }
              relations { nodes { type relatedIssue { id } } }
              customFields
            }
            pageInfo { hasNextPage endCursor }
          }
        }`,
        { teamId, first, after },
      );
      issues.push(...data.issues.nodes.map(normalizeLinearIssue));
      if (!data.issues.pageInfo.hasNextPage) return issues;
      after = data.issues.pageInfo.endCursor ?? null;
      if (!after) throw new Error("Linear pagination omitted endCursor");
    }
    throw new Error("Linear pagination page limit exceeded");
  }

  async previewSetup(
    existing: Array<{
      id?: string;
      name: string;
      type: string;
      options?: string[];
    }>,
  ): Promise<LinearSetupPreview> {
    const desired = [
      {
        name: "Forge Repository Kind",
        type: "singleSelect",
        options: ["New", "Existing"],
      },
      { name: "Forge Repository", type: "text" },
      {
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
    const operations: LinearSetupOperation[] = [];
    for (const field of desired) {
      const found = existing.find((item) => item.name === field.name);
      if (!found)
        operations.push({
          kind: "create_field",
          resource: field.name,
          after: field,
        });
      else if (found.type !== field.type)
        operations.push({
          kind: "update_field",
          resource: field.name,
          fieldId: found.id,
          before: found,
          after: field,
        });
      else
        for (const option of field.options ?? [])
          if (!found.options?.includes(option))
            operations.push({
              kind: "create_option",
              resource: `${field.name}/${option}`,
              fieldId: found.id,
              before: found.options ?? [],
              after: [...(found.options ?? []), option],
            });
    }
    const canonical = JSON.stringify(operations);
    return {
      operations,
      warnings: [],
      fingerprint: createHash("sha256").update(canonical).digest("hex"),
    };
  }

  async applySetup(
    preview: LinearSetupPreview,
    fingerprint: string,
  ): Promise<void> {
    if (preview.fingerprint !== fingerprint)
      throw new Error("SETUP_PREVIEW_CHANGED");
    for (const operation of preview.operations) {
      if (operation.kind === "create_field") {
        await this.query(
          "mutation ForgeCustomFieldCreate($input: CustomFieldCreateInput!) { customFieldCreate(input: $input) { success customField { id } } }",
          { input: operation.after },
        );
        continue;
      }
      if (!operation.fieldId)
        throw new Error(
          `Linear custom field ID missing for ${operation.resource}`,
        );
      const input =
        operation.kind === "create_option"
          ? { options: operation.after }
          : operation.after;
      await this.query(
        "mutation ForgeCustomFieldUpdate($id: String!, $input: CustomFieldUpdateInput!) { customFieldUpdate(id: $id, input: $input) { success customField { id } } }",
        { id: operation.fieldId, input },
      );
    }
  }

  async comment(issueId: string, body: string): Promise<string> {
    const data = await this.query<{
      commentCreate: { comment: { id: string } };
    }>(
      "mutation ForgeComment($issueId: String!, $body: String!) { commentCreate(input: { issueId: $issueId, body: $body }) { comment { id } } }",
      { issueId, body },
    );
    return data.commentCreate.comment.id;
  }

  async transition(issueId: string, stateId: string): Promise<void> {
    await this.query(
      "mutation ForgeTransition($issueId: String!, $stateId: String!) { issueUpdate(id: $issueId, input: { stateId: $stateId }) { success } }",
      { issueId, stateId },
    );
  }
}

export const normalizeLinearIssue = (
  issue: LinearIssueNode,
): NormalizedLinearIssue => ({
  externalId: issue.id,
  identifier: issue.identifier,
  title: issue.title,
  description: issue.description ?? "",
  state: issue.state.name,
  stateId: issue.state.id,
  labels: (issue.labels?.nodes ?? []).map(({ name }) => name).sort(),
  blockedByExternalIds: (issue.relations?.nodes ?? [])
    .filter(({ type }) => type === "blocks" || type === "blockedBy")
    .map(({ relatedIssue }) => relatedIssue.id)
    .sort(),
  customFields: issue.customFields ?? {},
  url: issue.url,
  createdAt: issue.createdAt,
  updatedAt: issue.updatedAt,
});

export class FetchLinearTransport implements LinearTransport {
  constructor(
    private readonly endpoint: string,
    private readonly token: string,
    private readonly fetcher: typeof fetch = fetch,
  ) {}

  async request<T>(
    query: string,
    variables: Record<string, unknown>,
  ): Promise<{
    data?: T;
    errors?: Array<{ message: string }>;
    retryAfterMs?: number;
  }> {
    const response = await this.fetcher(this.endpoint, {
      method: "POST",
      headers: {
        authorization: this.token,
        "content-type": "application/json",
      },
      body: JSON.stringify({ query, variables }),
    });
    if (response.status === 429)
      return {
        retryAfterMs: Math.ceil(
          Number(response.headers.get("retry-after") ?? "1") * 1000,
        ),
      };
    if (!response.ok) throw new Error(`Linear HTTP ${response.status}`);
    return (await response.json()) as {
      data?: T;
      errors?: Array<{ message: string }>;
    };
  }
}

export class FakeLinearServer implements LinearTransport {
  readonly requests: Array<{
    query: string;
    variables: Record<string, unknown>;
  }> = [];
  readonly responses: unknown[] = [];

  enqueue(response: unknown): void {
    this.responses.push(response);
  }

  async request<T>(
    query: string,
    variables: Record<string, unknown>,
  ): Promise<{
    data?: T;
    errors?: Array<{ message: string }>;
    retryAfterMs?: number;
  }> {
    this.requests.push({ query, variables });
    const response = this.responses.shift();
    if (response === undefined)
      throw new Error("No fake Linear response queued");
    return response as {
      data?: T;
      errors?: Array<{ message: string }>;
      retryAfterMs?: number;
    };
  }
}
