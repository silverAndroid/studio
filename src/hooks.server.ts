import type { Handle } from '@sveltejs/kit';

export const handle: Handle = async ({ event, resolve }) => {
    // Basic Hono API integration (if needed for later)
    // if (event.url.pathname.startsWith('/api')) {
    //     return await app.fetch(event.request, event.platform?.env);
    // }

    const response = await resolve(event);
    return response;
};
