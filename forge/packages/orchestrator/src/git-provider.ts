export type GitProviderKind = "github" | "gitea";

export interface RepositorySpec {
  owner: string;
  name: string;
  description?: string;
  private?: boolean;
}

export interface CreatedRepository {
  provider: GitProviderKind;
  externalId: string;
  owner: string;
  name: string;
  cloneUrl: string;
  webUrl: string;
  private: boolean;
}

export interface GitProvider {
  readonly kind: GitProviderKind;
  createRepository(spec: RepositorySpec): Promise<CreatedRepository>;
}

export interface GitHttpTransport {
  request(
    path: string,
    init: RequestInit,
  ): Promise<{ status: number; body: unknown }>;
}

const validName = (name: string): string => {
  const normalized = name
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9._-]+/g, "-")
    .replace(/^[.-]+|[.-]+$/g, "")
    .slice(0, 100);
  if (!normalized)
    throw new Error("Repository name is empty after sanitization");
  return normalized;
};

abstract class RestGitProvider implements GitProvider {
  abstract readonly kind: GitProviderKind;

  constructor(
    protected readonly transport: GitHttpTransport,
    private readonly credential: string,
    private readonly collisionLimit = 20,
  ) {}

  protected abstract path(owner: string): string;
  protected abstract authorization(token: string): string;
  protected abstract map(
    body: Record<string, unknown>,
    spec: Required<Pick<RepositorySpec, "owner" | "name">> & RepositorySpec,
  ): CreatedRepository;

  async createRepository(spec: RepositorySpec): Promise<CreatedRepository> {
    const base = validName(spec.name);
    for (let collision = 0; collision <= this.collisionLimit; collision += 1) {
      const name = collision === 0 ? base : `${base}-${collision + 1}`;
      const requestSpec = { ...spec, name, private: spec.private ?? true };
      const response = await this.transport.request(this.path(spec.owner), {
        method: "POST",
        headers: {
          authorization: this.authorization(this.credential),
          "content-type": "application/json",
        },
        body: JSON.stringify({
          name,
          description: spec.description ?? "",
          private: requestSpec.private,
        }),
      });
      if (response.status === 409 || response.status === 422) continue;
      if (response.status < 200 || response.status >= 300)
        throw new Error(
          `${this.kind} repository creation failed with HTTP ${response.status}`,
        );
      return this.map(response.body as Record<string, unknown>, requestSpec);
    }
    throw new Error(`Repository name collision limit exceeded for ${base}`);
  }
}

export class GitHubProvider extends RestGitProvider {
  readonly kind = "github" as const;
  protected path(owner: string): string {
    return `/orgs/${encodeURIComponent(owner)}/repos`;
  }
  protected authorization(token: string): string {
    return `Bearer ${token}`;
  }
  protected map(
    body: Record<string, unknown>,
    spec: Required<Pick<RepositorySpec, "owner" | "name">> & RepositorySpec,
  ): CreatedRepository {
    return {
      provider: this.kind,
      externalId: String(body.id),
      owner: spec.owner,
      name: String(body.name ?? spec.name),
      cloneUrl: String(body.clone_url),
      webUrl: String(body.html_url),
      private:
        body.private === undefined
          ? (spec.private ?? true)
          : Boolean(body.private),
    };
  }
}

export class GiteaProvider extends RestGitProvider {
  readonly kind = "gitea" as const;
  protected path(owner: string): string {
    return `/api/v1/orgs/${encodeURIComponent(owner)}/repos`;
  }
  protected authorization(token: string): string {
    return `token ${token}`;
  }
  protected map(
    body: Record<string, unknown>,
    spec: Required<Pick<RepositorySpec, "owner" | "name">> & RepositorySpec,
  ): CreatedRepository {
    return {
      provider: this.kind,
      externalId: String(body.id),
      owner: spec.owner,
      name: String(body.name ?? spec.name),
      cloneUrl: String(body.clone_url),
      webUrl: String(body.html_url),
      private:
        body.private === undefined
          ? (spec.private ?? true)
          : Boolean(body.private),
    };
  }
}

export class FetchGitTransport implements GitHttpTransport {
  constructor(
    private readonly baseUrl: string,
    private readonly fetcher: typeof fetch = fetch,
  ) {}

  async request(
    path: string,
    init: RequestInit,
  ): Promise<{ status: number; body: unknown }> {
    const response = await this.fetcher(new URL(path, this.baseUrl), init);
    let body: unknown = null;
    if (response.headers.get("content-type")?.includes("json"))
      body = await response.json();
    return { status: response.status, body };
  }
}

export class FakeGitServer implements GitHttpTransport {
  readonly requests: Array<{ path: string; init: RequestInit }> = [];
  private readonly repositories = new Set<string>();
  private nextId = 1;

  constructor(private readonly baseUrl = "https://git.invalid") {}

  reserve(owner: string, name: string): void {
    this.repositories.add(`${owner}/${name}`);
  }

  async request(
    path: string,
    init: RequestInit,
  ): Promise<{ status: number; body: unknown }> {
    this.requests.push({ path, init });
    const body = JSON.parse(String(init.body)) as {
      name: string;
      private: boolean;
    };
    const segments = path.split("/");
    const owner = decodeURIComponent(segments.at(-2) ?? "unknown");
    const key = `${owner}/${body.name}`;
    if (this.repositories.has(key))
      return { status: 422, body: { message: "already exists" } };
    this.repositories.add(key);
    const webUrl = `${this.baseUrl}/${key}`;
    return {
      status: 201,
      body: {
        id: this.nextId++,
        name: body.name,
        private: body.private,
        clone_url: `${webUrl}.git`,
        html_url: webUrl,
      },
    };
  }
}
