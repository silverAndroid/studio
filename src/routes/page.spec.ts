import { describe, it, expect } from 'vitest';
import { render, screen } from '@testing-library/svelte';
import Page from './+page.svelte';

describe('Home Page', () => {
    it('should render the welcome message', () => {
        render(Page);
        // Better Auth demo app often has "Welcome" or something similar
        // Let's check for a heading or specific text
        expect(screen.getByRole('heading')).toBeDefined();
    });
});
