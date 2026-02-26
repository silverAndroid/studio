import { describe, it, expect } from 'vitest';
import { env } from 'cloudflare:test';
import { drizzle } from 'drizzle-orm/d1';
import * as schema from './schema';

describe('Database Schema Integration', () => {
    it('should have the correct table structures with actual D1', async () => {
        // Use the actual D1 binding from the test environment
        const db = drizzle(env.DB, { schema });

        // Verify we can query each table
        const recipesResult = await db.select().from(schema.recipes).limit(1);
        expect(recipesResult).toBeDefined();
        expect(Array.isArray(recipesResult)).toBe(true);

        const ingredientsResult = await db.select().from(schema.ingredients).limit(1);
        expect(ingredientsResult).toBeDefined();
        expect(Array.isArray(ingredientsResult)).toBe(true);

        const inventoryResult = await db.select().from(schema.inventory).limit(1);
        expect(inventoryResult).toBeDefined();
        expect(Array.isArray(inventoryResult)).toBe(true);
    });

    it('should be able to insert and retrieve an ingredient', async () => {
        const db = drizzle(env.DB, { schema });

        // Insert a test ingredient
        const testIngredient = {
            name: 'Test Ingredient',
            unit: 'grams'
        };

        const insertResult = await db.insert(schema.ingredients).values(testIngredient).returning();
        expect(insertResult.length).toBe(1);
        expect(insertResult[0].name).toBe(testIngredient.name);
        expect(insertResult[0].unit).toBe(testIngredient.unit);
        expect(insertResult[0].id).toBeDefined();

        // Verify we can retrieve it
        const retrieved = await db.select().from(schema.ingredients).where(eq(schema.ingredients.id, insertResult[0].id));
        expect(retrieved.length).toBe(1);
        expect(retrieved[0].name).toBe(testIngredient.name);
    });
});

import { eq } from 'drizzle-orm';
