import {
  migrateDatabaseUrl,
  PostgresDecisionRepository,
  PostgresForgeRepository,
} from "@forge/db";
import { serve } from "@hono/node-server";
import { createApp } from "./app.js";
import { PostgresApiRepository } from "./postgres-api.js";
import { PostgresApiControls } from "./postgres-controls.js";
import { discoverWorkflow, WorkflowManager } from "./workflow.js";

const port = Number.parseInt(process.env.PORT ?? "3001", 10);
if (!Number.isSafeInteger(port) || port < 1 || port > 65_535)
  throw new Error("PORT must be a valid TCP port");

const databaseUrl = process.env.DATABASE_URL;
if (!databaseUrl) throw new Error("DATABASE_URL is required");

await migrateDatabaseUrl(databaseUrl);
const repository = new PostgresForgeRepository(databaseUrl);
const decisions = new PostgresDecisionRepository(repository.client);
const workflow = new WorkflowManager(await discoverWorkflow(process.cwd()));
await workflow.load();
const app = createApp({
  repository: new PostgresApiRepository(repository),
  controls: new PostgresApiControls(repository, decisions),
  workflow,
});
const server = serve({ fetch: app.fetch, hostname: "0.0.0.0", port });

const shutdown = (): void => {
  server.close(() => {
    void repository.close().finally(() => {
      process.exitCode = 0;
    });
  });
};
process.once("SIGINT", shutdown);
process.once("SIGTERM", shutdown);
