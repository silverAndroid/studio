const orchestratorOrigin = () =>
  (import.meta.env.ORCHESTRATOR_URL ?? "http://localhost:3001").replace(
    /\/$/,
    "",
  );

export const proxyToOrchestrator = async (
  request: Request,
  upstreamPath: string,
  extraHeaders?: HeadersInit,
): Promise<Response> => {
  const incoming = new URL(request.url);
  const target = new URL(upstreamPath, `${orchestratorOrigin()}/`);
  target.search = incoming.search;
  const headers = new Headers(request.headers);
  headers.delete("host");
  headers.delete("connection");
  for (const [name, value] of new Headers(extraHeaders))
    headers.set(name, value);
  const response = await fetch(target, {
    method: request.method,
    headers,
    body:
      request.method === "GET" || request.method === "HEAD"
        ? undefined
        : request.body,
    redirect: "manual",
    duplex: "half",
  } as RequestInit);
  const responseHeaders = new Headers(response.headers);
  responseHeaders.delete("content-length");
  return new Response(response.body, {
    status: response.status,
    statusText: response.statusText,
    headers: responseHeaders,
  });
};
