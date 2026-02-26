import type { Handle } from '@sveltejs/kit';
import app from './api';

export const handle: Handle = async ({ event, resolve }) => {
    if (event.url.pathname.startsWith('/api')) {
        return await app.fetch(event.request, event.platform?.env);
    }

    return await resolve(event);
};
