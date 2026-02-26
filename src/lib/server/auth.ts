import { betterAuth } from 'better-auth/minimal';
import { drizzleAdapter } from 'better-auth/adapters/drizzle';
import { sveltekitCookies } from 'better-auth/svelte-kit';
import { env } from '$env/dynamic/private';
import { getRequestEvent } from '$app/server';
import { createDb } from '$lib/server/db';

// Mock D1 for static analysis/CLI
const mockD1 = {
	prepare: () => ({ bind: () => ({ all: () => ({}), run: () => ({}) }) }),
	batch: () => ([]),
	exec: () => ({})
} as unknown as D1Database;

export const auth = betterAuth({
	baseURL: env.ORIGIN || 'http://localhost:5173',
	secret: env.BETTER_AUTH_SECRET || 'secret',
	database: drizzleAdapter(createDb(mockD1), { provider: 'sqlite' }),
	emailAndPassword: { enabled: true },
	plugins: [sveltekitCookies(getRequestEvent)]
});

export const getAuth = (d1: D1Database) => betterAuth({
	baseURL: env.ORIGIN || 'http://localhost:5173',
	secret: env.BETTER_AUTH_SECRET || 'secret',
	database: drizzleAdapter(createDb(d1), { provider: 'sqlite' }),
	emailAndPassword: { enabled: true },
	plugins: [sveltekitCookies(getRequestEvent)]
});
