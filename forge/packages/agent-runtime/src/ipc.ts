import type {
  ChildToParentIpc,
  JsonValue,
  ParentToChildIpc,
  RuntimePlan,
  RuntimePrompt,
} from "./types.js";

const UUID =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const ISO_TIMESTAMP =
  /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(?:\.\d+)?(?:Z|[+-]\d{2}:\d{2})$/;
const ENV_KEY = /^[A-Z_][A-Z0-9_]*$/;

const isRecord = (value: unknown): value is Record<string, unknown> =>
  typeof value === "object" && value !== null && !Array.isArray(value);
const isString = (value: unknown): value is string => typeof value === "string";
const isNonEmpty = (value: unknown): value is string =>
  isString(value) && value.trim().length > 0;
const isUuid = (value: unknown): value is string =>
  isString(value) && UUID.test(value);
const isTimestamp = (value: unknown): value is string =>
  isString(value) &&
  ISO_TIMESTAMP.test(value) &&
  !Number.isNaN(Date.parse(value));
const isRelativePath = (value: unknown): value is string =>
  isString(value) &&
  value.length > 0 &&
  value.length <= 4_096 &&
  !value.startsWith("/") &&
  !value.includes("\\") &&
  !value.split("/").some((part) => part === "" || part === "..");
const isStringArray = (value: unknown): value is string[] =>
  Array.isArray(value) && value.every(isString);
const isNonNegative = (value: unknown): value is number =>
  typeof value === "number" && Number.isFinite(value) && value >= 0;
const isInteger = (value: unknown): value is number =>
  Number.isInteger(value) && isNonNegative(value);

const hasOnly = (
  value: Record<string, unknown>,
  keys: readonly string[],
): boolean => Object.keys(value).every((key) => keys.includes(key));

export const isJsonValue = (value: unknown): value is JsonValue => {
  if (value === null || typeof value === "string" || typeof value === "boolean")
    return true;
  if (typeof value === "number") return Number.isFinite(value);
  if (Array.isArray(value)) return value.every(isJsonValue);
  return isRecord(value) && Object.values(value).every(isJsonValue);
};

const validBase = (value: Record<string, unknown>): boolean =>
  value.protocolVersion === 1 &&
  isUuid(value.messageId) &&
  isUuid(value.runId) &&
  isTimestamp(value.sentAt);

const validPrompt = (value: unknown): value is RuntimePrompt => {
  if (!isRecord(value)) return false;
  const options = value.options;
  if (
    !hasOnly(value, [
      "id",
      "runId",
      "kind",
      "question",
      "options",
      "status",
      "allowFreeText",
      "createdAt",
      "answeredAt",
    ]) ||
    !isUuid(value.id) ||
    !isUuid(value.runId) ||
    !["choice", "multi_choice", "text"].includes(String(value.kind)) ||
    !isNonEmpty(value.question) ||
    !Array.isArray(options) ||
    options.length > 25 ||
    !options.every(
      (option) =>
        isRecord(option) &&
        hasOnly(option, ["id", "label", "description"]) &&
        isNonEmpty(option.id) &&
        isNonEmpty(option.label) &&
        (option.description === undefined || isString(option.description)),
    ) ||
    !["pending", "answered", "expired", "cancelled"].includes(
      String(value.status),
    ) ||
    typeof value.allowFreeText !== "boolean" ||
    !isTimestamp(value.createdAt) ||
    !(value.answeredAt === null || isTimestamp(value.answeredAt))
  )
    return false;
  return value.kind === "text" ? options.length === 0 : options.length > 0;
};

const STACKS = [
  "tanstack_start",
  "android",
  "ios",
  "kmp",
  "ktor",
  "cloudflare_workers",
];

const validPlan = (value: unknown): value is RuntimePlan =>
  isRecord(value) &&
  hasOnly(value, [
    "id",
    "runId",
    "version",
    "status",
    "productBrief",
    "selectedStack",
    "steps",
    "createdAt",
  ]) &&
  isUuid(value.id) &&
  isUuid(value.runId) &&
  isInteger(value.version) &&
  value.version > 0 &&
  [
    "draft",
    "pending",
    "approved",
    "rejected",
    "superseded",
    "cancelled",
  ].includes(String(value.status)) &&
  isNonEmpty(value.productBrief) &&
  STACKS.includes(String(value.selectedStack)) &&
  Array.isArray(value.steps) &&
  value.steps.length > 0 &&
  value.steps.every(
    (step) =>
      isRecord(step) &&
      hasOnly(step, ["id", "title", "description", "dependsOn"]) &&
      isNonEmpty(step.id) &&
      isNonEmpty(step.title) &&
      isNonEmpty(step.description) &&
      isStringArray(step.dependsOn),
  ) &&
  isTimestamp(value.createdAt);

const validCommand = (value: unknown): boolean =>
  isRecord(value) &&
  hasOnly(value, ["executable", "args", "cwd", "envKeys", "reason"]) &&
  isNonEmpty(value.executable) &&
  isStringArray(value.args) &&
  value.args.length <= 256 &&
  value.args.every((arg) => arg.length <= 4096) &&
  isRelativePath(value.cwd) &&
  isStringArray(value.envKeys) &&
  value.envKeys.every((key) => ENV_KEY.test(key)) &&
  isNonEmpty(value.reason);

export const parseParentIpc = (input: unknown): ParentToChildIpc => {
  if (!isRecord(input) || !validBase(input) || !isString(input.type))
    throw new Error("Invalid parent IPC envelope");
  const base = ["protocolVersion", "messageId", "runId", "sentAt", "type"];
  let valid = false;
  switch (input.type) {
    case "session.start":
      valid =
        hasOnly(input, [
          ...base,
          "sessionId",
          "systemPrompt",
          "input",
          "resume",
        ]) &&
        isUuid(input.sessionId) &&
        isNonEmpty(input.systemPrompt) &&
        isNonEmpty(input.input) &&
        typeof input.resume === "boolean";
      break;
    case "session.answer":
      valid =
        hasOnly(input, [...base, "promptId", "optionIds", "text"]) &&
        isUuid(input.promptId) &&
        isStringArray(input.optionIds) &&
        (input.text === undefined || isString(input.text));
      break;
    case "tool.result":
      valid =
        hasOnly(input, [...base, "requestId", "ok", "result", "error"]) &&
        isUuid(input.requestId) &&
        typeof input.ok === "boolean" &&
        (input.result === undefined || isJsonValue(input.result)) &&
        (input.error === undefined || isString(input.error));
      break;
    case "session.cancel":
      valid = hasOnly(input, [...base, "reason"]) && isNonEmpty(input.reason);
      break;
    case "session.shutdown":
      valid = hasOnly(input, base);
      break;
  }
  if (!valid) throw new Error(`Invalid parent IPC message: ${input.type}`);
  return input as unknown as ParentToChildIpc;
};

export const parseChildIpc = (input: unknown): ChildToParentIpc => {
  if (!isRecord(input) || !validBase(input) || !isString(input.type))
    throw new Error("Invalid child IPC envelope");
  const base = ["protocolVersion", "messageId", "runId", "sentAt", "type"];
  let valid = false;
  switch (input.type) {
    case "session.ready":
      valid = hasOnly(input, [...base, "sessionId"]) && isUuid(input.sessionId);
      break;
    case "session.message":
      valid =
        hasOnly(input, [...base, "role", "content"]) &&
        ["assistant", "tool"].includes(String(input.role)) &&
        isString(input.content);
      break;
    case "session.summary":
      valid = hasOnly(input, [...base, "content"]) && isString(input.content);
      break;
    case "session.prompt":
      valid = hasOnly(input, [...base, "prompt"]) && validPrompt(input.prompt);
      break;
    case "session.plan":
      valid = hasOnly(input, [...base, "plan"]) && validPlan(input.plan);
      break;
    case "tool.request":
      valid =
        hasOnly(input, [...base, "requestId", "name", "input"]) &&
        isUuid(input.requestId) &&
        isNonEmpty(input.name) &&
        isJsonValue(input.input);
      break;
    case "command.request":
      valid =
        hasOnly(input, [...base, "commandId", "command"]) &&
        isUuid(input.commandId) &&
        validCommand(input.command);
      break;
    case "usage":
      valid =
        hasOnly(input, [
          ...base,
          "provider",
          "model",
          "inputTokens",
          "outputTokens",
          "costUsd",
        ]) &&
        isNonEmpty(input.provider) &&
        isNonEmpty(input.model) &&
        isInteger(input.inputTokens) &&
        isInteger(input.outputTokens) &&
        isNonNegative(input.costUsd);
      break;
    case "session.completed":
      valid =
        hasOnly(input, [...base, "outcome", "error"]) &&
        ["completed", "cancelled", "failed"].includes(String(input.outcome)) &&
        (input.error === undefined || isString(input.error));
      break;
  }
  if (!valid) throw new Error(`Invalid child IPC message: ${input.type}`);
  return input as unknown as ChildToParentIpc;
};
