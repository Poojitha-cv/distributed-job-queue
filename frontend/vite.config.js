export default { esbuild: { jsx: 'automatic' }, server: { proxy: { '/api': { target: 'http://localhost:8080', rewrite: p => p.slice(4) } } } };
