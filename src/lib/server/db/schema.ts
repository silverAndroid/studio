import { integer, sqliteTable, text, real } from 'drizzle-orm/sqlite-core';
import { sql } from 'drizzle-orm';

export const recipes = sqliteTable('recipes', {
	id: text('id').primaryKey().$defaultFn(() => crypto.randomUUID()),
	name: text('name').notNull(),
	description: text('description'),
	instructions: text('instructions'),
	category: text('category'), // e.g., Breakfast, Tactical Snack
	prepTime: integer('prep_time'), // in minutes
	totalTime: integer('total_time'), // in minutes
	macroVeg: integer('macro_veg').default(50).notNull(), // percentage
	macroProtein: integer('macro_protein').default(25).notNull(), // percentage
	macroCarb: integer('macro_carb').default(25).notNull(), // percentage
    createdAt: integer('created_at', { mode: 'timestamp_ms' })
        .default(sql`(cast(unixepoch('subsecond') * 1000 as integer))`)
        .notNull(),
    updatedAt: integer('updated_at', { mode: 'timestamp_ms' })
        .default(sql`(cast(unixepoch('subsecond') * 1000 as integer))`)
        .$onUpdate(() => new Date())
        .notNull(),
});

export const ingredients = sqliteTable('ingredients', {
	id: text('id').primaryKey().$defaultFn(() => crypto.randomUUID()),
	name: text('name').notNull(),
	unit: text('unit').notNull(), // e.g., grams, oz, count
    createdAt: integer('created_at', { mode: 'timestamp_ms' })
        .default(sql`(cast(unixepoch('subsecond') * 1000 as integer))`)
        .notNull(),
});

export const inventory = sqliteTable('inventory', {
	id: text('id').primaryKey().$defaultFn(() => crypto.randomUUID()),
	ingredientId: text('ingredient_id').notNull().references(() => ingredients.id, { onDelete: 'cascade' }),
	quantity: real('quantity').notNull().default(0),
	minStockLevel: real('min_stock_level').notNull().default(0),
    updatedAt: integer('updated_at', { mode: 'timestamp_ms' })
        .default(sql`(cast(unixepoch('subsecond') * 1000 as integer))`)
        .$onUpdate(() => new Date())
        .notNull(),
});

export * from './auth.schema';
