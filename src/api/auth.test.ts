import { describe, it, expect } from 'vitest';
import app from './index';

describe('Basic Authentication Middleware', () => {
    it('should return 401 Unauthorized if X-COPS-Passkey is missing', async () => {
        const res = await app.request('/api/health', {}, { COPS_PASSKEY: 'any' });
        expect(res.status).toBe(401);
        const body = await res.json();
        expect(body.error).toBe('Unauthorized');
    });

    it('should return 401 Unauthorized if X-COPS-Passkey is incorrect', async () => {
        const res = await app.request('/api/health', {
            headers: {
                'X-COPS-Passkey': 'wrong-passkey'
            }
        }, {
            COPS_PASSKEY: 'correct-passkey'
        });
        expect(res.status).toBe(401);
    });

    it('should allow access if X-COPS-Passkey is correct', async () => {
        const mockD1 = {
            prepare: () => ({
                run: async () => ({})
            })
        } as unknown as D1Database;

        const res = await app.request('/api/health', {
            headers: {
                'X-COPS-Passkey': 'correct-passkey'
            }
        }, {
            COPS_PASSKEY: 'correct-passkey',
            DB: mockD1
        });
        expect(res.status).toBe(200);
    });
});
