import { createFileRoute } from "@tanstack/react-router";
import { proxyToOrchestrator } from "../lib/proxy";

export const Route = createFileRoute("/events/$runId")({
  server: {
    handlers: {
      GET: ({ request, params }) =>
        proxyToOrchestrator(
          request,
          `/api/runs/${encodeURIComponent(params.runId)}/events`,
          { Accept: "text/event-stream", "Cache-Control": "no-cache" },
        ),
    },
  },
});
