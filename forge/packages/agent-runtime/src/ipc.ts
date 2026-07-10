import {
  type ChildToParentIpc,
  ChildToParentIpcSchema,
  JsonValueSchema,
  type ParentToChildIpc,
  ParentToChildIpcSchema,
} from "@forge/contracts";
import type { JsonValue } from "./types.js";

export const isJsonValue = (value: unknown): value is JsonValue =>
  JsonValueSchema.safeParse(value).success;

export const parseParentIpc = (input: unknown): ParentToChildIpc => {
  const parsed = ParentToChildIpcSchema.safeParse(input);
  if (!parsed.success)
    throw new Error("Invalid parent IPC message", { cause: parsed.error });
  return parsed.data;
};

export const parseChildIpc = (input: unknown): ChildToParentIpc => {
  const parsed = ChildToParentIpcSchema.safeParse(input);
  if (!parsed.success)
    throw new Error("Invalid child IPC message", { cause: parsed.error });
  return parsed.data;
};
