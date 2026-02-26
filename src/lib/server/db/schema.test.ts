import { describe, it, expect } from 'vitest';
import { task } from './schema';

describe('Database Schema', () => {
    it('should define the task table correctly', () => {
        expect(task).toBeDefined();
        expect(task.id).toBeDefined();
        expect(task.title).toBeDefined();
        expect(task.priority).toBeDefined();
    });

    it('should have a default priority of 1', () => {
        // Checking the default value via internal drizzle structure
        // This is a bit implementation-specific but ensures the schema is defined as intended
        expect(task.priority.default).toBe(1);
    });

    it('should have a default ID generation function', () => {
        expect(task.id.defaultFn).toBeDefined();
        const id = task.id.defaultFn!();
        expect(id).toBeDefined();
        expect(typeof id).toBe('string');
        expect(id.length).toBeGreaterThan(0);
    });
});
