import { createFileRoute } from "@tanstack/react-router";
import { proxyToOrchestrator } from "../lib/proxy";

const handler = ({
  request,
  params,
}: {
  request: Request;
  params: { _splat?: string };
}) => proxyToOrchestrator(request, `/api/${params._splat ?? ""}`);

export const Route = createFileRoute("/api/$")({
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
