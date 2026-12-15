import type { AxiosRequestConfig } from 'axios';

export const isPagesBuild = import.meta.env.MODE === 'pages';
const configuredApi = import.meta.env.VITE_API_BASE_URL?.trim();

export const isPagesPreview = isPagesBuild && !configuredApi;
export const apiBaseUrl = configuredApi || 'http://localhost:8080/api';

export const apiDeploymentConfig: AxiosRequestConfig = isPagesPreview
  ? {
      adapter: async () => {
        throw new Error('Bản xem trước chưa kết nối máy chủ.');
      },
    }
  : { baseURL: apiBaseUrl };
