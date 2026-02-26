import { Hono } from 'hono';
import { createDb } from '../lib/server/db';

type Bindings = {
    DB: D1Database;
};

const app = new Hono<{ Bindings: Bindings }>().basePath('/api');

app.get('/health', async (c) => {
    try {
        // Simple query to verify D1 is working
        // Note: In local development with wrangler, c.env.DB should be available
        if (c.env?.DB) {
            await c.env.DB.prepare('SELECT 1').run();
            return c.json({
                status: 'healthy',
                database: 'connected',
                timestamp: new Date().toISOString(),
                service: 'Culinary Ops API'
            });
        } else {
            return c.json({
                status: 'degraded',
                database: 'missing binding',
                timestamp: new Date().toISOString()
            }, 500);
        }
    } catch (e) {
        return c.json({
            status: 'degraded',
            database: 'error',
            error: e instanceof Error ? e.message : String(e),
            timestamp: new Date().toISOString()
        }, 500);
    }
});

export default app;
