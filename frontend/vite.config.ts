import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const apiMode = env.VITE_API_MODE === 'real' ? 'real' : 'mock';
  const apiBaseUrl = env.VITE_API_BASE_URL ?? '/api/v1';
  // 本地真实模式通常只需设置 VITE_API_MODE=real。若 API 使用相对路径，
  // 则默认转发到同机 Spring Boot，避免 Vite 将 /api/v1/* 回退为 index.html。
  // 部署环境或其他后端地址仍可由 VITE_API_PROXY_TARGET 显式覆盖。
  const target = env.VITE_API_PROXY_TARGET
    ?? (apiMode === 'real' && apiBaseUrl.startsWith('/') ? 'http://localhost:8080' : undefined);
  return {
    plugins: [react()],
    // Real local mode keeps the browser on /api/v1 and proxies only through
    // Vite; MSW is disabled by VITE_API_MODE=real in main.tsx.
    server: target ? { proxy: { '/api/v1': { target, changeOrigin: true } } } : undefined,
  };
});
