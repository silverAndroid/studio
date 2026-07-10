import { drizzle, type PostgresJsDatabase } from "drizzle-orm/postgres-js";
import postgres, { type Options, type Sql } from "postgres";
import * as schema from "./schema.js";

export interface ForgeDatabase {
  client: Sql;
  db: PostgresJsDatabase<typeof schema>;
  close(): Promise<void>;
}

export const createForgeDatabase = (
  databaseUrl: string,
  options: Options<Record<string, never>> = {},
): ForgeDatabase => {
  const client = postgres(databaseUrl, options);
  const db = drizzle(client, { schema });
  return {
    client,
    db,
    close: async () => {
      await client.end();
    },
  };
};
