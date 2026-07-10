import type {
  ApplicabilityContext,
  ApplicabilityResult,
  AvailableCapability,
  CapabilityRequirement,
  GeneratorDefinition,
} from "./types.js";

const ID_PATTERN = /^[a-z0-9]+(?:[._-][a-z0-9]+)*$/;

const capabilityMatches = (
  requirement: CapabilityRequirement,
  available: AvailableCapability,
): boolean => {
  if (requirement.name !== available.name) return false;
  if (requirement.version && requirement.version !== available.version)
    return false;
  return Object.entries(requirement.attributes ?? {}).every(
    ([key, value]) => available.attributes?.[key] === value,
  );
};

const describeCapability = (capability: CapabilityRequirement): string => {
  const version = capability.version ? `@${capability.version}` : "";
  const attributes = Object.entries(capability.attributes ?? {})
    .sort(([left], [right]) => left.localeCompare(right))
    .map(([key, value]) => `${key}=${value}`);
  return `${capability.name}${version}${attributes.length > 0 ? `[${attributes.join(",")}]` : ""}`;
};

export class GeneratorRegistry {
  readonly #generators = new Map<string, GeneratorDefinition>();

  register(generator: GeneratorDefinition): this {
    const { metadata } = generator;
    if (!ID_PATTERN.test(metadata.id))
      throw new Error(`Invalid generator id: ${metadata.id}`);
    if (this.#generators.has(metadata.id))
      throw new Error(`Generator already registered: ${metadata.id}`);
    if (metadata.stacks.length === 0)
      throw new Error(`Generator has no stacks: ${metadata.id}`);
    if (!metadata.provenance.source || !metadata.provenance.version)
      throw new Error(`Generator provenance is incomplete: ${metadata.id}`);
    this.#generators.set(metadata.id, generator);
    return this;
  }

  get(id: string): GeneratorDefinition {
    const generator = this.#generators.get(id);
    if (!generator) throw new Error(`Unknown generator: ${id}`);
    return generator;
  }

  list(): readonly GeneratorDefinition[] {
    return [...this.#generators.values()].sort((a, b) =>
      a.metadata.id.localeCompare(b.metadata.id),
    );
  }

  applicability(
    id: string,
    context: ApplicabilityContext,
  ): ApplicabilityResult {
    const generator = this.get(id);
    const reasons: string[] = [];
    if (!generator.metadata.stacks.includes(context.stack))
      reasons.push(`Generator does not support stack ${context.stack}`);
    const missingCapabilities = generator.metadata.requiredCapabilities.filter(
      (requirement) =>
        !context.capabilities.some((available) =>
          capabilityMatches(requirement, available),
        ),
    );
    if (missingCapabilities.length > 0)
      reasons.push(
        `Missing capabilities: ${missingCapabilities.map(describeCapability).join(", ")}`,
      );
    const custom = generator.isApplicable?.(context);
    if (custom === false)
      reasons.push("Generator-specific applicability check failed");
    else if (Array.isArray(custom)) reasons.push(...custom);
    return {
      applicable: reasons.length === 0,
      reasons,
      missingCapabilities,
    };
  }

  resolveComposition(
    ids: readonly string[],
    context: ApplicabilityContext,
  ): readonly GeneratorDefinition[] {
    if (ids.length === 0) throw new Error("At least one generator is required");
    const uniqueIds = new Set(ids);
    if (uniqueIds.size !== ids.length)
      throw new Error("Duplicate generator selection");
    const generators = ids.map((id) => this.get(id));
    for (const generator of generators) {
      const applicability = this.applicability(generator.metadata.id, context);
      if (!applicability.applicable)
        throw new Error(
          `Generator ${generator.metadata.id} is not applicable: ${applicability.reasons.join("; ")}`,
        );
      for (const other of generators) {
        if (other === generator) continue;
        if (generator.metadata.conflictsWith?.includes(other.metadata.id))
          throw new Error(
            `Generator conflict: ${generator.metadata.id} conflicts with ${other.metadata.id}`,
          );
        const allowed = generator.metadata.composesWith;
        if (allowed && !allowed.includes(other.metadata.id))
          throw new Error(
            `Generator ${generator.metadata.id} cannot compose with ${other.metadata.id}`,
          );
      }
    }
    return generators;
  }
}
