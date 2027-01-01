import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import tailwindcss from '@tailwindcss/vite'
import { fileURLToPath } from 'node:url'

export default defineConfig({
  plugins: [vue(), tailwindcss()],
  server: {
    fs: {
      allow: ['.', '../content', '../backend'].map((path) =>
        fileURLToPath(new URL(path, import.meta.url)),
      ),
    },
  },
})
