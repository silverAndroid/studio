import { Hono } from 'hono';
import { db } from '../lib/server/db';
import { ingredients, recipes, inventory } from '../lib/server/db/schema';
import { eq } from 'drizzle-orm';

type Bindings = {
    DB: D1Database;
    COPS_PASSKEY: string;
};

const app = new Hono<{ Bindings: Bindings }>().basePath('/api');

// Auth Middleware
app.use('*', async (c, next) => {
    const passkey = c.req.header('X-COPS-Passkey');
    const expected = c.env.COPS_PASSKEY;

    if (!passkey || passkey !== expected) {
        return c.json({ error: 'Unauthorized' }, 401);
    }
    await next();
});

app.get('/health', async (c) => {
    try {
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

// Ingredients CRUD
app.get('/ingredients', async (c) => {
    const result = await db.select().from(ingredients).execute();
    return c.json(result);
});

app.post('/ingredients', async (c) => {
    const body = await c.req.json();
    await db.insert(ingredients).values({
        name: body.name,
        unit: body.unit
    }).run();
    return c.json({ success: true }, 201);
});

export default app;
