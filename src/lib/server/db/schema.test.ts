import { describe, it, expect } from 'vitest';
import { recipes, ingredients, inventory } from './schema';

describe('Database Schema', () => {
    it('should define the core tables correctly', () => {
        expect(recipes).toBeDefined();
        expect(ingredients).toBeDefined();
        expect(inventory).toBeDefined();
    });

    it('should have default values for recipes', () => {
        expect(recipes.macroVeg.default).toBe(50);
        expect(recipes.macroProtein.default).toBe(25);
        expect(recipes.macroCarb.default).toBe(25);
    });

    it('should have default ID generation functions', () => {
        expect(recipes.id.defaultFn).toBeDefined();
        expect(ingredients.id.defaultFn).toBeDefined();
        expect(inventory.id.defaultFn).toBeDefined();
    });
});
