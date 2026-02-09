import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    host: '0.0.0.0',
    port: 3000,
    scriptPort: true,
    allowedHosts: ["i14a506.p.ssafy.io"],
    hmr: {
      host: "i14a506.p.ssafy.io",
      protocol: "ws",
      clientPort: 3000,
    },
    proxy: {
      "/api": {
        target: "http://backend:8080",
        changeOrigin: true,
        secure: false,
	ws: true,
	timeout: 0,
	proxyTimeout: 0,
	configure: (proxy, _options) => {
		proxy.on('proxyRes', (proxyRes, req, res) => {
			proxyRes.headers['X-Accel-Buffering'] = 'no';
			proxyRes.headers['Cache-Control'] = 'no-cache';
			proxyRes.headers['Connection'] = 'keep-alive';
		});
	},
      },
    },
  },
});
