// Local production build without Vite's config-file bundling step.
// `vite build` normally spawns esbuild to bundle vite.config.js; that child process
// is blocked in this sandbox (EPERM). Calling the JS API with configFile:false and
// esbuild:false avoids every esbuild invocation, because @vue/compiler-sfc is pure JS.
import { fileURLToPath } from 'node:url'
import { build } from 'vite'
import vue from '@vitejs/plugin-vue'

// fileURLToPath decodes %20 etc. — pathname alone breaks on "D:\deepseek harness\...".
const root = fileURLToPath(new URL('..', import.meta.url))

await build({
  configFile: false,
  root,
  plugins: [vue()],
  esbuild: false,
  logLevel: 'info',
  // Vite's Windows realpath optimisation shells out to `dir`; that spawn is blocked
  // in this sandbox, and preserveSymlinks skips the realpath lookup entirely.
  resolve: { preserveSymlinks: true },
  build: {
    outDir: 'dist',
    emptyOutDir: true,
    target: 'es2015',
    minify: 'terser',
    cssMinify: false,
    sourcemap: false,
    chunkSizeWarningLimit: 2000
  }
})
