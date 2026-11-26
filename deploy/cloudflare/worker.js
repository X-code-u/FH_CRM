// Cloudflare Worker：静态托管前端 + 反向代理 /api/v1 到本地后端隧道
export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (url.pathname === '/api' || url.pathname.startsWith('/api/')) {
      const origin = env.API_ORIGIN;
      if (!origin) {
        return new Response(
          JSON.stringify({ code: 500, msg: 'API_ORIGIN 未配置' }),
          { status: 500, headers: { 'content-type': 'application/json' } },
        );
      }

      const target = new URL(url.pathname + url.search, origin);
      const headers = new Headers(request.headers);
      headers.set('host', new URL(origin).host);

      const init = {
        method: request.method,
        headers,
        redirect: 'manual',
      };
      if (request.method !== 'GET' && request.method !== 'HEAD') {
        init.body = request.body;
      }

      try {
        return await fetch(target, init);
      } catch (e) {
        return new Response(
          JSON.stringify({
            code: 500,
            msg: '后端隧道不可达，请确认本地服务与隧道已启动',
            data: String(e),
          }),
          { status: 502, headers: { 'content-type': 'application/json' } },
        );
      }
    }

    return env.ASSETS.fetch(request);
  },
};
