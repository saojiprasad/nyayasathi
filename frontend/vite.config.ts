import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';
import { VitePWA } from 'vite-plugin-pwa';

export default defineConfig({
  plugins: [
    react(),
    VitePWA({
      registerType: 'prompt',
      includeAssets: ['brand-mark.svg', 'offline.html'],
      manifest: {
        name: 'NyayaSathi — AI Legal Assistant India',
        short_name: 'NyayaSathi',
        description: 'Plain-language legal information and guided legal services for India.',
        theme_color: '#143c36',
        background_color: '#f7f5ef',
        display: 'standalone',
        start_url: '/',
        scope: '/',
        lang: 'en-IN',
        categories: ['legal', 'education', 'productivity'],
        icons: [
          { src: '/brand-mark.svg', sizes: 'any', type: 'image/svg+xml', purpose: 'any maskable' }
        ],
        shortcuts: [
          { name: 'Ask legal assistant', short_name: 'Ask', url: '/app/chat' },
          { name: 'My matters', short_name: 'Matters', url: '/app/cases' }
        ]
      },
      workbox: {
        navigateFallback: '/index.html',
        globPatterns: ['**/*.{js,css,html,svg,json}'],
        runtimeCaching: [
          {
            urlPattern: ({ url }) => url.pathname.startsWith('/api/knowledge'),
            handler: 'NetworkFirst',
            options: {
              cacheName: 'legal-knowledge',
              networkTimeoutSeconds: 4,
              expiration: { maxEntries: 80, maxAgeSeconds: 60 * 60 * 24 * 7 }
            }
          }
        ]
      }
    })
  ],
  server: {
    port: 5173,
    proxy: {
      '/api': { target: process.env.VITE_DEV_API_TARGET || 'http://localhost:8080', changeOrigin: true }
    }
  }
});
