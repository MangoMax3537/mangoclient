import { fileURLToPath } from 'node:url';
import { defineConfig } from 'vite';
import { svelte } from '@sveltejs/vite-plugin-svelte';

// The in-game menu (ingame.html, src/ingame): the launcher's styles and components, built into MangoConfig's resources, where the
// game extracts it and Chromium loads it from disk. Relative paths, so it works from any folder.
const cosmetics = fileURLToPath(new URL('../mod/src/main/resources/assets/mangoconfig', import.meta.url));
const backgrounds = fileURLToPath(new URL('../assets/backgrounds', import.meta.url));

export default defineConfig({
  plugins: [svelte()],
  base: './',
  resolve: { alias: { '@backgrounds': backgrounds, '@cosmetics': cosmetics } },
  build: {
    outDir: fileURLToPath(new URL('../mod/src/main/resources/assets/mangoconfig/web/menu', import.meta.url)),
    emptyOutDir: true,
    target: 'es2022',
    assetsInlineLimit: 0,
    chunkSizeWarningLimit: 2000,
    rollupOptions: { input: fileURLToPath(new URL('./ingame.html', import.meta.url)) },
  },
});
