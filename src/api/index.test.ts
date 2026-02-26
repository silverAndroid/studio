import { describe, it, expect } from 'vitest';
import app from './index';

describe('API Health Check', () => {
    it('should return a healthy status when DB is available', async () => {
        const mockD1 = {
            prepare: () => ({
                run: async () => ({})
            })
        } as unknown as D1Database;

        const res = await app.request('/api/health', {}, { DB: mockD1 });
        expect(res.status).toBe(200);
        
        const body = await res.json();
        expect(body.status).toBe('healthy');
        expect(body.database).toBe('connected');
    });

    it('should return 500 when DB is missing', async () => {
        const res = await app.request('/api/health', {}, {});
        expect(res.status).toBe(500);
        
        const body = await res.json();
        expect(body.status).toBe('degraded');
        expect(body.database).toBe('missing binding');
    });

    it('should return 500 when DB query fails', async () => {
        const mockD1 = {
            prepare: () => ({
                run: async () => { throw new Error('DB Error'); }
            })
        } as unknown as D1Database;

        const res = await app.request('/api/health', {}, { DB: mockD1 });
        expect(res.status).toBe(500);
        
        const body = await res.json();
        expect(body.status).toBe('degraded');
        expect(body.database).toBe('error');
        expect(body.error).toBe('DB Error');
    });
});
