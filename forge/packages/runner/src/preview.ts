import { request as httpRequest } from "node:http";

export interface PreviewProcess {
  readonly pid: number;
  readonly result: Promise<unknown>;
  cancel(): void;
}

export interface PreviewRecord {
  id: string;
  port: number;
  state: "starting" | "ready" | "stopping" | "stopped" | "failed";
  lastActivityAt: number;
}

export class PreviewManager {
  private readonly previews = new Map<
    string,
    { record: PreviewRecord; process: PreviewProcess; timer: NodeJS.Timeout }
  >();

  constructor(private readonly now: () => number = Date.now) {}

  async start(
    id: string,
    port: number,
    idleTimeoutMs: number,
    launch: () => Promise<PreviewProcess>,
    readiness?: () => Promise<void>,
  ): Promise<PreviewRecord> {
    if (this.previews.has(id)) throw new Error(`preview already exists: ${id}`);
    validatePort(port);
    if (!Number.isSafeInteger(idleTimeoutMs) || idleTimeoutMs <= 0)
      throw new Error("invalid idle timeout");
    const process = await launch();
    const record: PreviewRecord = {
      id,
      port,
      state: "starting",
      lastActivityAt: this.now(),
    };
    const timer = setInterval(
      () => {
        if (this.now() - record.lastActivityAt >= idleTimeoutMs)
          this.stop(id, "idle timeout");
      },
      Math.min(idleTimeoutMs, 1_000),
    );
    timer.unref();
    this.previews.set(id, { record, process, timer });
    process.result.then(
      () => this.finish(id, record.state === "stopping" ? "stopped" : "failed"),
      () => this.finish(id, "failed"),
    );
    try {
      await readiness?.();
      record.state = "ready";
      return { ...record };
    } catch (error) {
      this.stop(id, "readiness failed");
      throw error;
    }
  }

  stop(id: string, _reason = "requested"): boolean {
    const preview = this.previews.get(id);
    if (!preview) return false;
    preview.record.state = "stopping";
    preview.process.cancel();
    return true;
  }

  touch(id: string): void {
    const preview = this.previews.get(id);
    if (preview?.record.state !== "ready")
      throw new Error("preview is not ready");
    preview.record.lastActivityAt = this.now();
  }

  get(id: string): PreviewRecord | undefined {
    const preview = this.previews.get(id);
    return preview ? { ...preview.record } : undefined;
  }

  private finish(id: string, state: "stopped" | "failed"): void {
    const preview = this.previews.get(id);
    if (!preview) return;
    clearInterval(preview.timer);
    preview.record.state = state;
  }
}

export interface TunnelRequest {
  method: string;
  path: string;
  headers: Readonly<Record<string, string>>;
  body?: Buffer;
}

export interface TunnelResponse {
  status: number;
  headers: Record<string, string>;
  body: Buffer;
}

export function tunnelHttp(
  port: number,
  input: TunnelRequest,
  maxResponseBytes = 8 * 1024 * 1024,
): Promise<TunnelResponse> {
  validatePort(port);
  if (
    !input.path.startsWith("/") ||
    input.path.includes("\r") ||
    input.path.includes("\n")
  )
    throw new Error("invalid tunnel path");
  if (!Number.isSafeInteger(maxResponseBytes) || maxResponseBytes <= 0)
    throw new Error("invalid response limit");
  const headers = sanitizeHeaders(input.headers);
  return new Promise((resolve, reject) => {
    const request = httpRequest({
      host: "127.0.0.1",
      port,
      method: input.method,
      path: input.path,
      headers,
      agent: false,
    });
    request.setTimeout(30_000, () =>
      request.destroy(new Error("preview tunnel timeout")),
    );
    request.once("error", reject);
    request.once("response", (response) => {
      const chunks: Buffer[] = [];
      let size = 0;
      response.on("data", (chunk: Buffer) => {
        size += chunk.byteLength;
        if (size > maxResponseBytes) {
          response.destroy(new Error("preview response exceeds limit"));
          return;
        }
        chunks.push(chunk);
      });
      response.once("error", reject);
      response.once("end", () =>
        resolve({
          status: response.statusCode ?? 502,
          headers: responseHeaders(response.headers),
          body: Buffer.concat(chunks),
        }),
      );
    });
    request.end(input.body);
  });
}

function sanitizeHeaders(
  input: Readonly<Record<string, string>>,
): Record<string, string> {
  const blocked = new Set([
    "connection",
    "host",
    "proxy-authorization",
    "transfer-encoding",
    "upgrade",
  ]);
  return Object.fromEntries(
    Object.entries(input).filter(
      ([name, value]) =>
        !blocked.has(name.toLowerCase()) && !/[\r\n]/.test(name + value),
    ),
  );
}

function responseHeaders(
  headers: import("node:http").IncomingHttpHeaders,
): Record<string, string> {
  return Object.fromEntries(
    Object.entries(headers)
      .filter(([, value]) => value !== undefined)
      .map(([name, value]) => [
        name,
        Array.isArray(value) ? value.join(", ") : String(value),
      ]),
  );
}

function validatePort(port: number): void {
  if (!Number.isInteger(port) || port < 1 || port > 65_535)
    throw new Error("invalid preview port");
}
