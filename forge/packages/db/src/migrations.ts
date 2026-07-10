import { createHash } from "node:crypto";
import { readdir, readFile } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import postgres, { type Sql, type TransactionSql } from "postgres";

export type MigrationDirection = "up" | "down";

export interface AppliedMigration {
  version: number;
  name: string;
  checksum: string;
  appliedAt: Date;
}

export interface MigrationResult {
  applied: string[];
  reverted: string[];
}

interface MigrationFile {
  version: number;
  name: string;
  direction: MigrationDirection;
  path: string;
  sql: string;
  checksum: string;
}

interface MigrationPair {
  version: number;
  name: string;
  up: MigrationFile;
  down: MigrationFile;
}

type MigrationSql = Sql | TransactionSql<Record<string, never>>;

const migrationPattern = /^(\d+)_([a-z0-9_]+)\.(up|down)\.sql$/;

export const defaultMigrationsDirectory = fileURLToPath(
  new URL("../migrations", import.meta.url),
);

const loadMigrations = async (directory: string): Promise<MigrationPair[]> => {
  const names = await readdir(directory);
  const files = await Promise.all(
    names.flatMap(async (name): Promise<MigrationFile[]> => {
      const match = migrationPattern.exec(name);
      if (!match) return [];
      const versionText = match[1];
      const migrationName = match[2];
      const direction = match[3];
      if (!versionText || !migrationName || !direction) return [];
      const version = Number(versionText);
      if (!Number.isSafeInteger(version) || version <= 0) {
        throw new Error(`Invalid migration version in ${name}`);
      }
      const path = `${directory}/${name}`;
      const sql = await readFile(path, "utf8");
      return [
        {
          version,
          name: migrationName,
          direction: direction as MigrationDirection,
          path,
          sql,
          checksum: createHash("sha256").update(sql).digest("hex"),
        },
      ];
    }),
  );
  const byVersion = new Map<
    number,
    Partial<Record<MigrationDirection, MigrationFile>>
  >();
  for (const file of files.flat()) {
    const pair = byVersion.get(file.version) ?? {};
    if (pair[file.direction]) {
      throw new Error(
        `Duplicate migration version ${file.version} for ${file.direction}`,
      );
    }
    pair[file.direction] = file;
    byVersion.set(file.version, pair);
  }
  const pairs: MigrationPair[] = [];
  for (const [version, pair] of byVersion) {
    if (!pair.up || !pair.down) {
      throw new Error(
        `Migration ${version} requires matching up and down files`,
      );
    }
    if (pair.up.name !== pair.down.name) {
      throw new Error(`Migration ${version} up/down names do not match`);
    }
    pairs.push({ version, name: pair.up.name, up: pair.up, down: pair.down });
  }
  return pairs.sort((left, right) => left.version - right.version);
};

const ensureJournal = async (sql: MigrationSql): Promise<void> => {
  await sql`
    CREATE TABLE IF NOT EXISTS forge_schema_migrations (
      version integer PRIMARY KEY CHECK (version > 0),
      name text NOT NULL,
      checksum text NOT NULL,
      applied_at timestamptz NOT NULL DEFAULT now()
    )
  `;
};

const readApplied = async (sql: MigrationSql): Promise<AppliedMigration[]> => {
  const rows = await sql<
    { version: number; name: string; checksum: string; applied_at: Date }[]
  >`SELECT version, name, checksum, applied_at FROM forge_schema_migrations ORDER BY version`;
  return rows.map((row) => ({
    version: row.version,
    name: row.name,
    checksum: row.checksum,
    appliedAt: row.applied_at,
  }));
};

const lockMigrations = async (sql: MigrationSql): Promise<void> => {
  await sql`
    SELECT pg_advisory_xact_lock(
      hashtext(current_schema()),
      hashtext('forge_schema_migrations')
    )
  `;
};

const validateHistory = (
  pairs: MigrationPair[],
  applied: AppliedMigration[],
): void => {
  const byVersion = new Map(pairs.map((pair) => [pair.version, pair]));
  for (const migration of applied) {
    const pair = byVersion.get(migration.version);
    if (!pair) {
      throw new Error(`Applied migration ${migration.version} is missing`);
    }
    if (
      migration.name !== pair.name ||
      migration.checksum !== pair.up.checksum
    ) {
      throw new Error(`Applied migration ${migration.version} was modified`);
    }
  }
  const maximumApplied = applied.at(-1)?.version ?? 0;
  const lowerPending = pairs.find(
    (pair) =>
      pair.version <= maximumApplied &&
      !applied.some((migration) => migration.version === pair.version),
  );
  if (lowerPending) {
    throw new Error(
      `Migration ${lowerPending.version} is lower than already applied migration ${maximumApplied}`,
    );
  }
};

export const listAppliedMigrations = async (
  sql: Sql,
): Promise<AppliedMigration[]> => {
  await ensureJournal(sql);
  return readApplied(sql);
};

export const migrateUp = async (
  sql: Sql,
  directory = defaultMigrationsDirectory,
): Promise<MigrationResult> => {
  const pairs = await loadMigrations(directory);
  const result = await sql.begin(async (transaction) => {
    await lockMigrations(transaction);
    await ensureJournal(transaction);
    const applied = await readApplied(transaction);
    validateHistory(pairs, applied);
    const appliedVersions = new Set(
      applied.map((migration) => migration.version),
    );
    const names: string[] = [];
    for (const pair of pairs) {
      if (appliedVersions.has(pair.version)) continue;
      await transaction.unsafe(pair.up.sql);
      await transaction`
        INSERT INTO forge_schema_migrations (version, name, checksum)
        VALUES (${pair.version}, ${pair.name}, ${pair.up.checksum})
      `;
      names.push(`${pair.version}_${pair.name}`);
    }
    return { applied: names, reverted: [] };
  });
  return result as MigrationResult;
};

export const migrateDown = async (
  sql: Sql,
  steps = 1,
  directory = defaultMigrationsDirectory,
): Promise<MigrationResult> => {
  if (!Number.isInteger(steps) || steps < 1) {
    throw new Error("Migration rollback steps must be a positive integer");
  }
  const pairs = await loadMigrations(directory);
  await ensureJournal(sql);
  const result = await sql.begin(async (transaction) => {
    await lockMigrations(transaction);
    const allApplied = await readApplied(transaction);
    validateHistory(pairs, allApplied);
    const byVersion = new Map(pairs.map((pair) => [pair.version, pair]));
    const applied = allApplied.reverse().slice(0, steps);
    const names: string[] = [];
    for (const migration of applied) {
      const pair = byVersion.get(migration.version);
      if (!pair) throw new Error(`Migration ${migration.version} is missing`);
      await transaction.unsafe(pair.down.sql);
      await transaction`DELETE FROM forge_schema_migrations WHERE version = ${migration.version}`;
      names.push(`${migration.version}_${migration.name}`);
    }
    return { applied: [], reverted: names };
  });
  return result as MigrationResult;
};

export const migrateDatabaseUrl = async (
  databaseUrl: string,
  direction: MigrationDirection = "up",
  directory = defaultMigrationsDirectory,
): Promise<MigrationResult> => {
  const sql = postgres(databaseUrl, { max: 1 });
  try {
    return direction === "up"
      ? await migrateUp(sql, directory)
      : await migrateDown(sql, 1, directory);
  } finally {
    await sql.end();
  }
};
