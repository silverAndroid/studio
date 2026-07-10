import { createFileRoute } from "@tanstack/react-router";
import { proxyToOrchestrator } from "../lib/proxy";

const handler = ({
  request,
  params,
}: {
  request: Request;
  params: { previewId: string; _splat?: string };
}) =>
  proxyToOrchestrator(
    request,
    `/api/previews/${encodeURIComponent(params.previewId)}/${params._splat ?? ""}`,
  );

export const Route = createFileRoute("/preview/$previewId/$")({
  server: {
    handlers: {
      GET: handler,
      POST: handler,
      PUT: handler,
      PATCH: handler,
      DELETE: handler,
    },
  },
});
