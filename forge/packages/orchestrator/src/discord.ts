import { createHash } from "node:crypto";

export interface DiscordPrompt {
  id: string;
  runId: string;
  kind: "choice" | "multi_choice" | "text";
  question: string;
  options: Array<{ id: string; label: string; description?: string }>;
  status: "pending" | "answered" | "expired" | "cancelled";
  expiresAt?: Date;
}

export interface DiscordInteraction {
  id: string;
  customId: string;
  channelId: string;
  memberId?: string;
  selectedValues?: string[];
  messageDeleted?: boolean;
}

export interface DiscordAnswerStore {
  answer(input: {
    promptId: string;
    idempotencyKey: string;
    actor: string;
    source: "discord";
    optionIds: string[];
  }): Promise<{ won: boolean }>;
}

export interface DiscordRest {
  post(channelId: string, payload: unknown): Promise<{ id: string }>;
  respond(
    interactionId: string,
    payload: { content: string; ephemeral: true },
  ): Promise<void>;
}

export interface GatewaySocket {
  send(payload: unknown): void;
  close(code?: number): void;
}

export interface GatewayConnector {
  connect(
    url: string | undefined,
    callbacks: {
      onDispatch: (event: GatewayEvent) => void;
      onClose: () => void;
    },
  ): Promise<GatewaySocket>;
}

export type GatewayEvent =
  | { op: "hello"; heartbeatIntervalMs: number }
  | { op: "heartbeat_ack" }
  | {
      op: "ready";
      sessionId: string;
      resumeGatewayUrl: string;
      sequence: number;
    }
  | { op: "resumed"; sequence: number }
  | { op: "dispatch"; sequence: number; interaction: DiscordInteraction };

export class DiscordRateLimiter {
  private availableAt = 0;
  private chain = Promise.resolve();

  constructor(
    private readonly minimumIntervalMs = 250,
    private readonly now: () => number = Date.now,
    private readonly delay: (milliseconds: number) => Promise<void> = (
      milliseconds,
    ) => new Promise((resolve) => setTimeout(resolve, milliseconds)),
  ) {}

  schedule<T>(operation: () => Promise<T>): Promise<T> {
    const run = async (): Promise<T> => {
      const wait = Math.max(0, this.availableAt - this.now());
      if (wait > 0) await this.delay(wait);
      this.availableAt = this.now() + this.minimumIntervalMs;
      return operation();
    };
    const result = this.chain.then(run, run);
    this.chain = result.then(
      () => undefined,
      () => undefined,
    );
    return result;
  }
}

const customId = (promptId: string, optionId?: string): string => {
  const encodedPrompt = encodeURIComponent(promptId);
  const encodedOption =
    optionId === undefined ? "" : encodeURIComponent(optionId);
  const signature = createHash("sha256")
    .update(`${promptId}\0${optionId ?? ""}`)
    .digest("hex")
    .slice(0, 12);
  return `forge:prompt:${encodedPrompt}:${encodedOption}:${signature}`;
};

const parseCustomId = (
  value: string,
): { promptId: string; optionId?: string } | undefined => {
  const match = /^forge:prompt:([^:]+):([^:]*):([a-f0-9]{12})$/.exec(value);
  if (!match?.[1]) return undefined;
  const promptId = decodeURIComponent(match[1]);
  const optionId = match[2] ? decodeURIComponent(match[2]) : undefined;
  if (customId(promptId, optionId) !== value) return undefined;
  return { promptId, optionId };
};

export class DiscordAdapter {
  private readonly prompts = new Map<string, DiscordPrompt>();

  constructor(
    private readonly channelId: string,
    private readonly forgeBaseUrl: string,
    private readonly rest: DiscordRest,
    private readonly answers: DiscordAnswerStore,
    private readonly limiter = new DiscordRateLimiter(),
  ) {}

  async notifyRun(runId: string, message: string): Promise<string> {
    const response = await this.limiter.schedule(() =>
      this.rest.post(this.channelId, {
        content: `${message}\n${new URL(`/runs/${encodeURIComponent(runId)}`, this.forgeBaseUrl)}`,
      }),
    );
    return response.id;
  }

  async postPrompt(prompt: DiscordPrompt): Promise<string> {
    if (prompt.kind === "text")
      throw new Error(
        "Discord does not accept free-text prompts; answer in Forge",
      );
    if (prompt.options.length === 0 || prompt.options.length > 25)
      throw new Error("Discord prompts require 1-25 options");
    this.prompts.set(prompt.id, structuredClone(prompt));
    const components = [
      {
        type: 1,
        components:
          prompt.options.length <= 5
            ? prompt.options.map((option) => ({
                type: 2,
                style: 1,
                custom_id: customId(prompt.id, option.id),
                label: option.label,
              }))
            : [
                {
                  type: 3,
                  custom_id: customId(prompt.id),
                  min_values: 1,
                  max_values:
                    prompt.kind === "multi_choice" ? prompt.options.length : 1,
                  options: prompt.options.map((option) => ({
                    label: option.label,
                    value: option.id,
                    ...(option.description === undefined
                      ? {}
                      : { description: option.description }),
                  })),
                },
              ],
      },
    ];
    const response = await this.limiter.schedule(() =>
      this.rest.post(this.channelId, {
        content: `${prompt.question}\n${new URL(`/runs/${encodeURIComponent(prompt.runId)}`, this.forgeBaseUrl)}`,
        components,
      }),
    );
    return response.id;
  }

  async interaction(
    interaction: DiscordInteraction,
  ): Promise<"accepted" | "rejected"> {
    const reject = async (content: string): Promise<"rejected"> => {
      await this.rest.respond(interaction.id, { content, ephemeral: true });
      return "rejected";
    };
    if (interaction.channelId !== this.channelId)
      return reject("This prompt belongs to another channel.");
    if (!interaction.memberId)
      return reject("Only configured-channel members may answer.");
    if (interaction.messageDeleted)
      return reject("This prompt message was deleted. Answer in Forge.");
    const parsedCustomId = parseCustomId(interaction.customId);
    const prompt = parsedCustomId
      ? this.prompts.get(parsedCustomId.promptId)
      : undefined;
    if (
      prompt?.status !== "pending" ||
      (prompt.expiresAt && prompt.expiresAt <= new Date())
    )
      return reject("This prompt is stale. Answer in Forge.");
    const selected =
      interaction.selectedValues ??
      (parsedCustomId?.optionId === undefined ? [] : [parsedCustomId.optionId]);
    const allowed = new Set(prompt.options.map(({ id }) => id));
    if (selected.length === 0 || selected.some((id) => !allowed.has(id)))
      return reject("The selected answer is invalid.");
    if (prompt.kind === "choice" && selected.length !== 1)
      return reject("Choose exactly one answer.");
    const result = await this.answers.answer({
      promptId: prompt.id,
      idempotencyKey: interaction.id,
      actor: interaction.memberId,
      source: "discord",
      optionIds: selected,
    });
    if (!result.won) return reject("This prompt was already answered.");
    prompt.status = "answered";
    await this.rest.respond(interaction.id, {
      content: "Answer recorded.",
      ephemeral: true,
    });
    return "accepted";
  }
}

export class DiscordGatewayLifecycle {
  private socket?: GatewaySocket;
  private heartbeat?: NodeJS.Timeout;
  private reconnect?: NodeJS.Timeout;
  private sequence?: number;
  private session?: { id: string; url: string };
  private stopped = false;
  private missedAck = false;
  private attempts = 0;

  constructor(
    private readonly connector: GatewayConnector,
    private readonly token: string,
    private readonly onInteraction: (
      interaction: DiscordInteraction,
    ) => Promise<void>,
    private readonly random: () => number = Math.random,
  ) {}

  async start(): Promise<void> {
    this.stopped = false;
    await this.open();
  }

  stop(): void {
    this.stopped = true;
    if (this.heartbeat) clearInterval(this.heartbeat);
    if (this.reconnect) clearTimeout(this.reconnect);
    this.socket?.close(1000);
  }

  private async open(): Promise<void> {
    this.socket = await this.connector.connect(this.session?.url, {
      onDispatch: (event) => this.dispatch(event),
      onClose: () => this.closed(),
    });
  }

  private dispatch(event: GatewayEvent): void {
    if ("sequence" in event) this.sequence = event.sequence;
    if (event.op === "hello") {
      if (this.heartbeat) clearInterval(this.heartbeat);
      this.missedAck = false;
      this.heartbeat = setInterval(() => {
        if (this.missedAck) {
          this.socket?.close(4000);
          return;
        }
        this.missedAck = true;
        this.socket?.send({ op: 1, d: this.sequence ?? null });
      }, event.heartbeatIntervalMs);
      this.heartbeat.unref();
      this.socket?.send(
        this.session
          ? {
              op: 6,
              d: {
                token: this.token,
                session_id: this.session.id,
                seq: this.sequence ?? null,
              },
            }
          : {
              op: 2,
              d: {
                token: this.token,
                intents: 0,
                properties: {
                  os: process.platform,
                  browser: "forge",
                  device: "forge",
                },
              },
            },
      );
    } else if (event.op === "heartbeat_ack") this.missedAck = false;
    else if (event.op === "ready") {
      this.session = { id: event.sessionId, url: event.resumeGatewayUrl };
      this.attempts = 0;
    } else if (event.op === "resumed") this.attempts = 0;
    else if (event.op === "dispatch")
      void this.onInteraction(event.interaction).catch(() => undefined);
  }

  private closed(): void {
    if (this.heartbeat) clearInterval(this.heartbeat);
    if (this.stopped || this.reconnect) return;
    const delay =
      Math.min(30_000, 500 * 2 ** this.attempts) * (0.8 + this.random() * 0.4);
    this.attempts += 1;
    this.reconnect = setTimeout(() => {
      this.reconnect = undefined;
      void this.open().catch(() => this.closed());
    }, delay);
    this.reconnect.unref();
  }
}

export class FakeDiscordRest implements DiscordRest {
  readonly posts: Array<{ channelId: string; payload: unknown }> = [];
  readonly responses: Array<{ interactionId: string; content: string }> = [];

  async post(channelId: string, payload: unknown): Promise<{ id: string }> {
    this.posts.push({ channelId, payload });
    return { id: String(this.posts.length) };
  }

  async respond(
    interactionId: string,
    payload: { content: string; ephemeral: true },
  ): Promise<void> {
    this.responses.push({ interactionId, content: payload.content });
  }
}
