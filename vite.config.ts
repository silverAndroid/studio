import { defineWorkersProject, readD1Migrations } from '@cloudflare/vitest-pool-workers/config';
import { defineConfig } from 'vitest/config';
import { sveltekit } from '@sveltejs/kit/vite';
import { SvelteKitPWA } from '@vite-pwa/sveltekit';
import path from 'node:path';

export default defineConfig({
	plugins: [
		sveltekit(),
		SvelteKitPWA({
			manifest: {
				name: 'Culinary Ops',
				short_name: 'COps',
				description: 'Tactical Culinary Management',
				theme_color: '#4CAF50',
				icons: [
					{
						src: 'favicon.svg',
						sizes: 'any',
						type: 'image/svg+xml',
						purpose: 'any maskable'
					}
				]
			}
		})
	],
	test: {
		expect: { requireAssertions: true },
		coverage: {
			provider: 'v8',
			reporter: ['text', 'json', 'html'],
			thresholds: {
				lines: 80,
				functions: 80,
				statements: 80,
				branches: 80
			},
			exclude: [
				'**/node_modules/**',
				'**/dist/**',
				'**/tests/**',
				'**/*.spec.ts',
				'**/*.test.ts',
				'src/routes/demo/**',
				'src/lib/server/db/auth.schema.ts',
				'svelte.config.js',
				'vite.config.ts',
				'drizzle.config.ts'
			]
		},
		projects: [
			{
				extends: './vite.config.ts',
				test: {
					name: 'client',
					browser: {
						provider: 'playwright', // or 'webdriverio'
						enabled: true,
						instances: [{ browser: 'chromium', headless: true }, { browser: 'firefox' }]
					},
					include: ['src/**/*.spec.{js,ts}'],
					exclude: ['src/lib/server/**']
				}
			},

			defineWorkersProject(async () => {
				const migrationsPath = path.join(__dirname, "drizzle");
				const migrations = await readD1Migrations(migrationsPath);

				return {
					test: {
						setupFiles: ["./src/test/apply-d1-migrations.ts"],
						name: 'server',
						include: ['src/**/*.test.{js,ts}'],

						poolOptions: {
							workers: {
								singleWorker: true,
								wrangler: { configPath: "./wrangler.toml" },
								miniflare: {
									// Add a test-only binding for migrations, so we can apply them in a
									// setup file
									bindings: { TEST_MIGRATIONS: migrations },
								},
							},
						},
					},
				}
			})
		]
	}
});
