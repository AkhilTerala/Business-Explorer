import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

const documentPolicy = [
  "default-src 'none'", "base-uri 'none'", "form-action 'self'", "script-src 'self'",
  "style-src 'self'", "connect-src 'self'", "img-src 'self'", "font-src 'self'",
].join('; ')

// Frame restrictions must be HTTP headers. Keep Vite's development-only refresh scripts usable.
const headers = {
  'Content-Security-Policy': "frame-ancestors 'none'",
  'X-Frame-Options': 'DENY',
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'no-referrer',
  'Permissions-Policy': 'camera=(), microphone=(), geolocation=(), payment=()',
}

export default defineConfig({
  plugins: [
    react(),
    {
      name: 'eb-document-policy',
      apply: 'build',
      transformIndexHtml() {
        return [{
          tag: 'meta',
          attrs: { 'http-equiv': 'Content-Security-Policy', content: documentPolicy },
          injectTo: 'head-prepend',
        }]
      },
    },
  ],
  server: {
    headers,
    port: 3000,
    strictPort: true,
    proxy: { '/api': process.env.EB_API_ORIGIN ?? 'http://127.0.0.1:8090' },
  },
  preview: { headers },
})
