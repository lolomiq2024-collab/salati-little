const UPSTREAM = 'https://script.google.com/macros/s/AKfycbzChH6sHvZNK1-ymmlekHlRHQVJkM4VOjF-wH8tK-3-TI3Y1vliKPwkpxjrQX_5YafK/exec';

export default {
  async fetch(request) {
    const method = request.method.toUpperCase();
    if (method !== 'GET' && method !== 'POST') {
      return new Response('Method Not Allowed', {
        status: 405,
        headers: { Allow: 'GET, POST' }
      });
    }

    const incoming = new URL(request.url);
    const upstream = new URL(UPSTREAM);
    incoming.searchParams.forEach((value, key) => upstream.searchParams.append(key, value));

    const headers = new Headers(request.headers);
    headers.delete('host');
    headers.delete('content-length');
    const init = { method, headers, redirect: 'follow' };
    if (method === 'POST') init.body = request.body;

    const response = await fetch(upstream, init);
    const responseHeaders = new Headers(response.headers);
    responseHeaders.set('cache-control', 'no-store');
    responseHeaders.set('access-control-allow-origin', '*');
    return new Response(response.body, {
      status: response.status,
      headers: responseHeaders
    });
  }
};
