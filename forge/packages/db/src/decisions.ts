import { createHash, randomUUID } from "node:crypto";
import type { ApprovalId, PlanId, PromptId, RunId } from "@forge/contracts";
import {
  CommandApprovalSchema,
  CommandRequestSchema,
  PlanDecisionSchema,
  PlanSchema,
  PromptSchema,
  StackSchema,
} from "@forge/contracts";
import postgres, { type Sql, type TransactionSql } from "postgres";

export type StoredPrompt = ReturnType<typeof PromptSchema.parse>;
export type StoredPlan = ReturnType<typeof PlanSchema.parse>;
export type StoredPlanDecision = ReturnType<typeof PlanDecisionSchema.parse>;
export type StoredCommandApproval = ReturnType<
  typeof CommandApprovalSchema.parse
>;
export type CommandRequest = ReturnType<typeof CommandRequestSchema.parse>;

export interface NewPrompt {
  id?: PromptId;
  runId: RunId;
  kind: StoredPrompt["kind"];
  question: string;
  options: StoredPrompt["options"];
  allowFreeText: boolean;
  expiresAt?: Date | null;
}

export interface NewPlan {
  id?: PlanId;
  runId: RunId;
  version: number;
  status?: StoredPlan["status"];
  productBrief: string;
  selectedStack: StoredPlan["selectedStack"];
  steps: StoredPlan["steps"];
}

export interface PlanDecisionInput {
  planId: PlanId;
  decision: StoredPlanDecision["decision"];
  reason?: string;
  actor: string;
  expectedVersion: number;
  idempotencyKey: string;
}

export interface NewCommandApproval {
  id?: ApprovalId;
  runId: RunId;
  command: CommandRequest;
  reason?: string;
  expiresAt?: Date | null;
}

export interface CommandApprovalDecisionInput {
  approvalId: ApprovalId;
  decision: "approve" | "reject";
  reason?: string;
  actor: string;
  idempotencyKey: string;
}

type QuerySql = Sql | TransactionSql<Record<string, never>>;

type PromptRow = {
  id: PromptId;
  run_id: RunId;
  kind: StoredPrompt["kind"];
  question: string;
  status: StoredPrompt["status"];
  allow_free_text: boolean;
  created_at: Date;
  answered_at: Date | null;
};

type PromptOptionRow = {
  id: string;
  label: string;
  description: string | null;
};

type PlanRow = {
  id: PlanId;
  run_id: RunId;
  version: number;
  status: StoredPlan["status"];
  product_brief: string;
  selected_stack: StoredPlan["selectedStack"];
  steps: StoredPlan["steps"];
  created_at: Date;
};

type PlanDecisionRow = {
  id: ApprovalId;
  plan_id: PlanId;
  decision: StoredPlanDecision["decision"];
  reason: string | null;
  actor: string;
  idempotency_key: string;
  created_at: Date;
};

type CommandApprovalRow = {
  id: ApprovalId;
  run_id: RunId;
  command: CommandRequest;
  status: StoredCommandApproval["status"];
  decided_by: string | null;
  decided_at: Date | null;
  created_at: Date;
};

const mapPlan = (row: PlanRow): StoredPlan =>
  PlanSchema.parse({
    id: row.id,
    runId: row.run_id,
    version: row.version,
    status: row.status,
    productBrief: row.product_brief,
    selectedStack: row.selected_stack,
    steps: row.steps,
    createdAt: row.created_at.toISOString(),
  });

const mapPlanDecision = (row: PlanDecisionRow): StoredPlanDecision =>
  PlanDecisionSchema.parse({
    id: row.id,
    planId: row.plan_id,
    decision: row.decision,
    reason: row.reason,
    actor: row.actor,
    createdAt: row.created_at.toISOString(),
  });

const mapCommandApproval = (row: CommandApprovalRow): StoredCommandApproval =>
  CommandApprovalSchema.parse({
    id: row.id,
    runId: row.run_id,
    command: row.command,
    status: row.status,
    decidedBy: row.decided_by,
    decidedAt: row.decided_at?.toISOString() ?? null,
    createdAt: row.created_at.toISOString(),
  });

const prompt = async (
  sql: QuerySql,
  id: PromptId,
): Promise<StoredPrompt | null> => {
  const [row] = await sql<PromptRow[]>`SELECT * FROM prompts WHERE id = ${id}`;
  if (!row) return null;
  const options = await sql<PromptOptionRow[]>`
    SELECT id, label, description FROM prompt_options
    WHERE prompt_id = ${id}
    ORDER BY position
  `;
  return PromptSchema.parse({
    id: row.id,
    runId: row.run_id,
    kind: row.kind,
    question: row.question,
    options: options.map((option) => ({
      id: option.id,
      label: option.label,
      ...(option.description === null
        ? {}
        : { description: option.description }),
    })),
    status: row.status,
    allowFreeText: row.allow_free_text,
    createdAt: row.created_at.toISOString(),
    answeredAt: row.answered_at?.toISOString() ?? null,
  });
};

const commandFingerprint = (command: CommandRequest): string =>
  createHash("sha256")
    .update(
      JSON.stringify({
        executable: command.executable,
        args: command.args,
        cwd: command.cwd,
        envKeys: [...command.envKeys].sort(),
        reason: command.reason,
      }),
    )
    .digest("hex");

export class PostgresDecisionRepository {
  readonly client: Sql;

  constructor(databaseUrlOrClient: string | Sql) {
    this.client =
      typeof databaseUrlOrClient === "string"
        ? postgres(databaseUrlOrClient, { transform: { undefined: null } })
        : databaseUrlOrClient;
  }

  async createPrompt(input: NewPrompt): Promise<StoredPrompt> {
    return this.client.begin(async (sql) => {
      const id = input.id ?? (randomUUID() as PromptId);
      await sql`
        INSERT INTO prompts (
          id, run_id, kind, question, allow_free_text, expires_at
        ) VALUES (
          ${id}, ${input.runId}, ${input.kind}, ${input.question},
          ${input.allowFreeText}, ${input.expiresAt ?? null}
        )
      `;
      for (const [position, option] of input.options.entries()) {
        await sql`
          INSERT INTO prompt_options (
            prompt_id, id, position, label, description
          ) VALUES (
            ${id}, ${option.id}, ${position}, ${option.label},
            ${option.description ?? null}
          )
        `;
      }
      const created = await prompt(sql, id);
      if (!created) throw new Error("Prompt insert returned no row");
      return created;
    }) as Promise<StoredPrompt>;
  }

  getPrompt(id: PromptId): Promise<StoredPrompt | null> {
    return prompt(this.client, id);
  }

  async createPlan(input: NewPlan): Promise<StoredPlan> {
    const selectedStack = StackSchema.parse(input.selectedStack);
    const [row] = await this.client<PlanRow[]>`
      INSERT INTO plans (
        id, run_id, version, status, product_brief, selected_stack, steps
      ) VALUES (
        ${input.id ?? randomUUID()}, ${input.runId}, ${input.version},
        ${input.status ?? "pending"}, ${input.productBrief}, ${selectedStack},
        ${this.client.json(input.steps as never)}
      )
      RETURNING *
    `;
    if (!row) throw new Error("Plan insert returned no row");
    return mapPlan(row);
  }

  async getLatestPlan(runId: RunId): Promise<StoredPlan | null> {
    const [row] = await this.client<PlanRow[]>`
      SELECT * FROM plans WHERE run_id = ${runId}
      ORDER BY version DESC LIMIT 1
    `;
    return row ? mapPlan(row) : null;
  }

  async decidePlan(input: PlanDecisionInput): Promise<StoredPlanDecision> {
    return this.client.begin(async (sql) => {
      const [existing] = await sql<PlanDecisionRow[]>`
        SELECT * FROM plan_decisions
        WHERE idempotency_key = ${input.idempotencyKey}
      `;
      if (existing) {
        if (existing.plan_id !== input.planId)
          throw new Error(
            "Plan decision idempotency key belongs to another plan",
          );
        return mapPlanDecision(existing);
      }
      const [plan] = await sql<PlanRow[]>`
        SELECT * FROM plans WHERE id = ${input.planId} FOR UPDATE
      `;
      if (!plan) throw new Error(`Plan ${input.planId} does not exist`);
      if (plan.version !== input.expectedVersion)
        throw new Error(`Expected plan version ${input.expectedVersion}`);
      if (plan.status !== "pending")
        throw new Error(`Plan ${input.planId} is not pending`);
      const status: StoredPlan["status"] =
        input.decision === "approve"
          ? "approved"
          : input.decision === "cancel"
            ? "cancelled"
            : "rejected";
      const [decision] = await sql<PlanDecisionRow[]>`
        INSERT INTO plan_decisions (
          id, plan_id, decision, reason, actor, idempotency_key
        ) VALUES (
          ${randomUUID()}, ${input.planId}, ${input.decision},
          ${input.reason ?? null}, ${input.actor}, ${input.idempotencyKey}
        )
        RETURNING *
      `;
      if (!decision) throw new Error("Plan decision insert returned no row");
      await sql`UPDATE plans SET status = ${status} WHERE id = ${input.planId}`;
      return mapPlanDecision(decision);
    }) as Promise<StoredPlanDecision>;
  }

  async createCommandApproval(
    input: NewCommandApproval,
  ): Promise<StoredCommandApproval> {
    const command = CommandRequestSchema.parse(input.command);
    const [row] = await this.client<CommandApprovalRow[]>`
      INSERT INTO command_approvals (
        id, run_id, command, command_fingerprint, reason, expires_at
      ) VALUES (
        ${input.id ?? randomUUID()}, ${input.runId},
        ${this.client.json(command as never)}, ${commandFingerprint(command)},
        ${input.reason ?? null}, ${input.expiresAt ?? null}
      )
      RETURNING *
    `;
    if (!row) throw new Error("Command approval insert returned no row");
    return mapCommandApproval(row);
  }

  async getCommandApproval(
    id: ApprovalId,
  ): Promise<StoredCommandApproval | null> {
    const [row] = await this.client<CommandApprovalRow[]>`
      SELECT * FROM command_approvals WHERE id = ${id}
    `;
    return row ? mapCommandApproval(row) : null;
  }

  async decideCommandApproval(
    input: CommandApprovalDecisionInput,
  ): Promise<StoredCommandApproval> {
    const status = input.decision === "approve" ? "approved" : "rejected";
    const [row] = await this.client<CommandApprovalRow[]>`
      UPDATE command_approvals
      SET status = ${status}, reason = COALESCE(${input.reason ?? null}, reason),
          decision_idempotency_key = ${input.idempotencyKey},
          decided_by = ${input.actor}, decided_at = now()
      WHERE id = ${input.approvalId}
        AND status = 'pending'
        AND (expires_at IS NULL OR expires_at > now())
      RETURNING *
    `;
    if (row) return mapCommandApproval(row);
    const [existing] = await this.client<CommandApprovalRow[]>`
      SELECT * FROM command_approvals
      WHERE decision_idempotency_key = ${input.idempotencyKey}
    `;
    if (existing) {
      if (existing.id !== input.approvalId)
        throw new Error("Approval idempotency key belongs to another request");
      return mapCommandApproval(existing);
    }
    throw new Error(`Command approval ${input.approvalId} is not pending`);
  }

  async consumeCommandApproval(id: ApprovalId): Promise<StoredCommandApproval> {
    const [row] = await this.client<CommandApprovalRow[]>`
      UPDATE command_approvals
      SET status = 'consumed', consumed_at = now()
      WHERE id = ${id}
        AND status = 'approved'
        AND (expires_at IS NULL OR expires_at > now())
      RETURNING *
    `;
    if (!row) throw new Error(`Command approval ${id} cannot be consumed`);
    return mapCommandApproval(row);
  }

  async close(): Promise<void> {
    await this.client.end();
  }
}
