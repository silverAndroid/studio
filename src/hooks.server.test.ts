import { describe, it, expect, vi } from 'vitest';
import { handle } from './hooks.server';

describe('Server Hooks', () => {
    it('should route /api requests to the Hono app', async () => {
        const mockRequest = new Request('http://localhost/api/health', {
            headers: {
                'X-COPS-Passkey': 'correct-passkey'
            }
        });
        const mockEvent = {
            url: new URL('http://localhost/api/health'),
            request: mockRequest,
            platform: {
                env: {
                    DB: {
                        prepare: () => ({
                            run: async () => ({})
                        })
                    },
                    COPS_PASSKEY: 'correct-passkey'
                }
            }
        } as any;

        const mockResolve = vi.fn();

        const response = await handle({ event: mockEvent, resolve: mockResolve });
        
        expect(response).toBeDefined();
        expect(mockResolve).not.toHaveBeenCalled();
        expect(response.status).toBe(200);
    });

    it('should pass other requests to resolve', async () => {
        const mockRequest = new Request('http://localhost/other');
        const mockEvent = {
            url: new URL('http://localhost/other'),
            request: mockRequest
        } as any;

        const mockResponse = new Response('ok');
        const mockResolve = vi.fn().mockResolvedValue(mockResponse);

        const response = await handle({ event: mockEvent, resolve: mockResolve });
        
        expect(response).toBe(mockResponse);
        expect(mockResolve).toHaveBeenCalled();
    });
});
