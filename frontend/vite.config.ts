import { defineConfig, loadEnv, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';

function embedding(ancestrais: string): Plugin {
  const origens = ancestrais.split(/\s+/).filter(Boolean).map((origem) => {
    const url = new URL(origem);
    if (url.origin !== origem || !['http:', 'https:'].includes(url.protocol)) {
      throw new Error('Configure apenas origens HTTP(S) completas em VITE_WIDGET_ANCESTORS.');
    }
    return url.origin;
  });
  const middleware = (server: { middlewares: { use: (fn: import('vite').Connect.NextHandleFunction) => unknown } }) => {
    server.middlewares.use((req, res, next) => {
      const path = new URL(req.url ?? '/', 'http://localhost').pathname;
      if (!path.startsWith('/api/')) {
        const widget = /^\/widget\/?$/.test(path);
        res.setHeader('Content-Security-Policy', 'frame-ancestors ' + (widget ? origens.join(' ') || "'none'" : "'none'"));
        if (!widget) res.setHeader('X-Frame-Options', 'DENY');
      }
      next();
    });
  };
  return { name: 'central-frame-ancestors', configureServer: middleware, configurePreviewServer: middleware };
}

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const proxy = { '/api': { target: env.CENTRAL_API_TARGET || 'http://127.0.0.1:8080' } };
  return {
    plugins: [react(), embedding(env.VITE_WIDGET_ANCESTORS ?? 'http://localhost:5173')],
    server: { host: '127.0.0.1', port: 5174, strictPort: true, proxy },
    preview: { host: '127.0.0.1', port: 5174, strictPort: true, proxy },
    build: {
      rolldownOptions: { output: { codeSplitting: { groups: [
        { name: 'react', test: /[\\/]node_modules[\\/](react|react-dom|scheduler)[\\/]/ },
        { name: 'ant-design', test: /[\\/]node_modules[\\/](antd|@ant-design)[\\/]/ },
        { name: 'rc-components', test: /[\\/]node_modules[\\/]@rc-component[\\/]/ },
      ] } } },
    },
  };
});
