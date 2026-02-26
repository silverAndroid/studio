import { describe, it, expect, vi } from 'vitest';
import app from './index';

describe('Ingredients CRUD API', () => {
    const passkey = 'testkey';
    
    const createMockD1 = (results: any[] = [], success = true) => {
        const stmt = {
            bind: vi.fn().mockReturnThis(),
            all: vi.fn().mockResolvedValue({ results }),
            run: vi.fn().mockResolvedValue({ success }),
            raw: vi.fn().mockResolvedValue(results),
            first: vi.fn().mockResolvedValue(results[0] || null),
        };
        return {
            prepare: vi.fn().mockReturnValue(stmt),
            batch: vi.fn().mockResolvedValue([]),
            exec: vi.fn().mockResolvedValue({ success }),
        } as unknown as D1Database;
    };

    it('should create a new ingredient', async () => {
        const mockD1 = createMockD1();

        const res = await app.request('/api/ingredients', {
            method: 'POST',
            headers: {
                'X-COPS-Passkey': passkey,
                'Content-Type': 'application/json'
            },
            body: JSON.stringify({ name: 'Salt', unit: 'grams' })
        }, { 
            DB: mockD1,
            COPS_PASSKEY: passkey
        });

        expect(res.status).toBe(201);
        const body = await res.json();
        expect(body.success).toBe(true);
    });

    it('should list all ingredients', async () => {
        // Use DB column names in mock results
        const mockD1 = createMockD1([{ id: '1', name: 'Salt', unit: 'grams', created_at: Date.now() }]);

        const res = await app.request('/api/ingredients', {
            headers: { 'X-COPS-Passkey': passkey }
        }, { 
            DB: mockD1,
            COPS_PASSKEY: passkey
        });

        expect(res.status).toBe(200);
        const body = await res.json();
        console.log('DEBUG: ingredients body:', JSON.stringify(body));
        expect(body.length).toBe(1);
        expect(body[0].name).toBe('Salt');
    });
});
