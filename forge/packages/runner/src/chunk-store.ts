import { createHash } from "node:crypto";
import { constants } from "node:fs";
import { link, lstat, mkdir, open, rm, unlink } from "node:fs/promises";
import { join } from "node:path";

const SHA256 = /^[a-f0-9]{64}$/;
const IO_BUFFER_BYTES = 64 * 1024;

export class ChunkStore {
  constructor(
    readonly root: string,
    private readonly maxChunkBytes = 256 * 1024 * 1024,
  ) {
    if (!Number.isSafeInteger(maxChunkBytes) || maxChunkBytes <= 0)
      throw new Error("invalid maximum chunk size");
  }

  async initialize(): Promise<void> {
    await mkdir(this.root, { recursive: true, mode: 0o700 });
    const info = await lstat(this.root);
    if (!info.isDirectory() || info.isSymbolicLink())
      throw new Error("chunk root is not a regular directory");
  }

  async has(sha256: string): Promise<boolean> {
    validateHash(sha256);
    try {
      const info = await lstat(this.chunkPath(sha256));
      if (!info.isFile() || info.isSymbolicLink())
        throw new Error(`chunk ${sha256} is not a regular file`);
      return true;
    } catch (error) {
      if (isNotFound(error)) return false;
      throw error;
    }
  }

  async read(sha256: string): Promise<Buffer> {
    validateHash(sha256);
    const file = await open(
      this.chunkPath(sha256),
      constants.O_RDONLY | constants.O_NOFOLLOW,
    );
    try {
      const info = await file.stat();
      assertRegularBounded(info, this.maxChunkBytes, sha256);
      const data = Buffer.allocUnsafe(info.size);
      const hash = createHash("sha256");
      let offset = 0;
      while (offset < data.length) {
        const { bytesRead } = await file.read(
          data,
          offset,
          Math.min(IO_BUFFER_BYTES, data.length - offset),
          offset,
        );
        if (bytesRead === 0) throw new Error(`short read for chunk ${sha256}`);
        hash.update(data.subarray(offset, offset + bytesRead));
        offset += bytesRead;
      }
      if (hash.digest("hex") !== sha256)
        throw new Error(`corrupt chunk ${sha256}`);
      return data;
    } finally {
      await file.close();
    }
  }

  async append(
    sha256: string,
    offset: number,
    data: Buffer,
    final: boolean,
  ): Promise<void> {
    validateHash(sha256);
    if (!Number.isSafeInteger(offset) || offset < 0)
      throw new Error("invalid chunk offset");
    if (offset + data.byteLength > this.maxChunkBytes)
      throw new Error(`chunk ${sha256} exceeds size limit`);
    await this.initialize();
    const target = this.chunkPath(sha256);
    if (await this.has(sha256)) {
      if (offset === 0 && final && digest(data) === sha256) return;
      throw new Error(`chunk ${sha256} already exists`);
    }
    const partial = `${target}.partial`;
    const flags =
      offset === 0
        ? constants.O_CREAT |
          constants.O_EXCL |
          constants.O_WRONLY |
          constants.O_NOFOLLOW
        : constants.O_RDWR | constants.O_NOFOLLOW;
    const file = await open(partial, flags, 0o600);
    try {
      const info = await file.stat();
      assertRegularBounded(info, this.maxChunkBytes, sha256);
      if (info.size !== offset)
        throw new Error(`expected offset ${info.size}, received ${offset}`);
      let written = 0;
      while (written < data.length) {
        const result = await file.write(
          data,
          written,
          data.length - written,
          offset + written,
        );
        if (result.bytesWritten === 0) throw new Error("short chunk write");
        written += result.bytesWritten;
      }
      await file.sync();
    } finally {
      await file.close();
    }
    if (!final) return;
    if ((await digestFile(partial, this.maxChunkBytes)) !== sha256) {
      await rm(partial, { force: true });
      throw new Error(`chunk digest mismatch for ${sha256}`);
    }
    try {
      await link(partial, target);
    } catch (error) {
      if (isExists(error)) throw new Error(`chunk ${sha256} already exists`);
      throw error;
    }
    await unlink(partial);
  }

  private chunkPath(sha256: string): string {
    return join(this.root, sha256);
  }
}

export function digest(data: NodeJS.ArrayBufferView): string {
  return createHash("sha256").update(data).digest("hex");
}

export function validateHash(value: string): void {
  if (!SHA256.test(value)) throw new Error("invalid sha256");
}

async function digestFile(path: string, maximum: number): Promise<string> {
  const file = await open(path, constants.O_RDONLY | constants.O_NOFOLLOW);
  try {
    const info = await file.stat();
    assertRegularBounded(info, maximum, path);
    const hash = createHash("sha256");
    const buffer = Buffer.allocUnsafe(IO_BUFFER_BYTES);
    let offset = 0;
    while (offset < info.size) {
      const { bytesRead } = await file.read(
        buffer,
        0,
        Math.min(buffer.length, info.size - offset),
        offset,
      );
      if (bytesRead === 0) throw new Error(`short read for chunk ${path}`);
      hash.update(buffer.subarray(0, bytesRead));
      offset += bytesRead;
    }
    return hash.digest("hex");
  } finally {
    await file.close();
  }
}

function assertRegularBounded(
  info: Awaited<ReturnType<Awaited<ReturnType<typeof open>>["stat"]>>,
  maximum: number,
  name: string,
): void {
  if (!info.isFile()) throw new Error(`chunk ${name} is not a regular file`);
  if (info.size > maximum) throw new Error(`chunk ${name} exceeds size limit`);
}

function isNotFound(error: unknown): boolean {
  return error instanceof Error && "code" in error && error.code === "ENOENT";
}

function isExists(error: unknown): boolean {
  return error instanceof Error && "code" in error && error.code === "EEXIST";
}
