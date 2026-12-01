import fs from 'node:fs';
import path from 'node:path';
import { defineConfig, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';

function pwaIconsPlugin(): Plugin {
  const iconSource = path.resolve(
    __dirname,
    'app/src/main/res/drawable/ic_challenge_launcher_src.png'
  );
  const iconTargets = ['icon-192.png', 'icon-512.png', 'apple-touch-icon.png'];

  return {
    name: 'tariq-pwa-icons',
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const cleanUrl = (req.url || '').split('?')[0].replace(/^\//, '');
        if (iconTargets.includes(cleanUrl) && fs.existsSync(iconSource)) {
          res.setHeader('Content-Type', 'image/png');
          fs.createReadStream(iconSource).pipe(res);
          return;
        }
        next();
      });
    },
    closeBundle() {
      const distDir = path.resolve(__dirname, 'dist');
      if (!fs.existsSync(iconSource) || !fs.existsSync(distDir)) return;
      for (const fileName of iconTargets) {
        fs.copyFileSync(iconSource, path.join(distDir, fileName));
      }
    },
  };
}

function ogMetaUrlPlugin(): Plugin {
  const rawHost =
    process.env.VITE_PUBLIC_APP_URL ||
    process.env.VERCEL_PROJECT_PRODUCTION_URL ||
    process.env.VERCEL_URL ||
    'https://tariq-almazwad-web.vercel.app';
  const siteOrigin = rawHost.startsWith('http')
    ? rawHost.replace(/\/+$/, '')
    : `https://${rawHost.replace(/\/+$/, '')}`;

  return {
    name: 'tariq-og-meta-url',
    transformIndexHtml(html) {
      return html.replace(/%OG_SITE_ORIGIN%/g, siteOrigin);
    },
  };
}

export default defineConfig({
  plugins: [react(), pwaIconsPlugin(), ogMetaUrlPlugin()],
  // Allow standard Vite, Supabase, and Vercel/Next.js Supabase integration env prefixes
  envPrefix: ['VITE_', 'SUPABASE_', 'NEXT_PUBLIC_'],
  build: {
    outDir: 'dist',
    sourcemap: false,
  },
  server: {
    host: true,
    port: 5173,
    allowedHosts: true,
    fs: {
      allow: ['.'],
    },
  },
});
