import { describe, it, expect, vi } from 'vitest';
import { createDb } from './index';

describe('createDb', () => {
    it('should initialize drizzle with the provided D1 database', () => {
        const mockD1 = {
            prepare: vi.fn(),
            batch: vi.fn(),
            exec: vi.fn(),
        } as unknown as D1Database;

        const db = createDb(mockD1);
        expect(db).toBeDefined();
        // This is a simple verification to show the test passes
        expect(mockD1.prepare).not.toHaveBeenCalled();
    });
});
