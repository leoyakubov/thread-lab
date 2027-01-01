import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import tailwindcss from '@tailwindcss/vite'
import { fileURLToPath } from 'node:url'

export default defineConfig({
  plugins: [vue(), tailwindcss()],
  preview: { proxy: { '/api': 'http://127.0.0.1:8787' } },
  server: {
    proxy: { '/api': 'http://127.0.0.1:8787' },
    fs: {
      allow: ['.', '../content', '../backend'].map((path) =>
        fileURLToPath(new URL(path, import.meta.url)),
      ),
    },
  },
})
