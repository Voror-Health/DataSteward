import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import path from 'path'
import { fileURLToPath } from 'url'

import { KNOWN_ROUTES } from './src/services/routes.ts'

const __dirname = path.dirname(fileURLToPath(import.meta.url))

// With base './' the asset URLs in index.html are relative (./assets/...), which breaks on deep links
// such as /vhp-datasteward/dsa/<uuid>: the browser would ask for /vhp-datasteward/dsa/assets/....
// In the WAR, SpaForwardFilter serves index.html with <base href="<context path>/"> already in it.
// This script is the fallback (dev server, index.html opened directly): it adds a <base> only if
// there is none, working out the context path with the same rule as getAppBasePath() in routes.ts.
function contextPathBase() {
  const script = `<script>(function(){if(document.querySelector('base'))return;var r=${JSON.stringify(KNOWN_ROUTES)};var p=location.pathname,i=-1;` +
    `r.forEach(function(x){var j=p.indexOf('/'+x);if(j>0&&(i<0||j<i))i=j;});var b;` +
    `if(i>0){b=p.substring(0,i)+'/';}else{var s=p.split('/').filter(Boolean);` +
    `b=(s.length&&r.indexOf(s[0])<0&&s[0].indexOf('.')<0)?'/'+s[0]+'/':'/';}` +
    `var e=document.createElement('base');e.href=b;document.head.appendChild(e);})();</script>`
  return {
    name: 'context-path-base',
    transformIndexHtml(html) {
      return html.replace('<head>', '<head>' + script)
    },
  }
}

export default defineConfig({
  plugins: [vue(), contextPathBase()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, 'src'),
    },
    extensions: ['.ts', '.tsx', '.js', '.jsx', '.json', '.vue'],
  },
  base: './',
  build: {
    // Built to dist/, then bundled into the API WAR root by the api module's
    // maven-war-plugin (single combined artifact — see module README). base:'./'
    // keeps asset paths relative so the WAR works under any context path; the <base>
    // (SpaForwardFilter, or contextPathBase above) anchors them at the webapp root, and
    // lazy route chunks resolve against import.meta.url.
    outDir: 'dist',
    rollupOptions: {
      output: {
        manualChunks: {
          vendor: ['vue', 'vue-router', 'pinia'],
        },
      },
    },
  },
  server: {
    port: 3100,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/public': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
