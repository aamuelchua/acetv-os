import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  base: './',
  build: {
    outDir: 'dist',
    assetsDir: 'assets',
    emptyOutDir: true,
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: process.env.VITE_TV_URL || 'http://192.168.53.225:8080',
        changeOrigin: true,
      },
      '/media': {
        target: process.env.VITE_TV_URL || 'http://192.168.53.225:8080',
        changeOrigin: true,
      },
    },
  },
});
