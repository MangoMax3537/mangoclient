// mangoclient.com, built by Astro into static files (dist/). English lives in /en/, German in /de/; / forwards by browser language.
import { defineConfig } from 'astro/config';
import sitemap from '@astrojs/sitemap';

export default defineConfig({
  site: 'https://mangoclient.com',
  trailingSlash: 'always',
  build: { format: 'directory', inlineStylesheets: 'never' },
  // Astro's dev toolbar loads nothing from other hosts, but it is not needed here
  devToolbar: { enabled: false },
  integrations: [
    sitemap({
      // the forwarding pages (/, /launcher/, ...) are not content
      filter: (page) => /\/(en|de)\//.test(page) && !/\/docs\/search\//.test(page),
      i18n: { defaultLocale: 'en', locales: { en: 'en', de: 'de' } },
    }),
  ],
});
