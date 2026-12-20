import axios from "axios";

const configuredApiBaseUrl = import.meta.env.VITE_API_URL?.trim();
const apiBaseUrl = (() => {
    if (!configuredApiBaseUrl) {
        return "/api";
    }

    if (configuredApiBaseUrl.startsWith("/") && !configuredApiBaseUrl.startsWith("//")) {
        return configuredApiBaseUrl;
    }

    try {
        const url = new URL(configuredApiBaseUrl);
        if (url.protocol === "http:" || url.protocol === "https:") {
            return configuredApiBaseUrl;
        }
    } catch {
        // Fall through to the local Vite proxy for invalid configuration.
    }

    console.warn("Invalid VITE_API_URL; expected an absolute HTTP(S) URL or a relative path. Using /api.");
    return "/api";
})();

const api = axios.create({
    baseURL: apiBaseUrl,
    withCredentials: true,
    headers: {
        "Content-Type": "application/json",
    },
});

const refreshApi = axios.create({
    baseURL: apiBaseUrl,
    withCredentials: true,
});

api.interceptors.response.use(
    (response) => response,
    async (error) => {
        const originalRequest = error.config;

        if (
            error.response?.status === 401 &&
            !originalRequest._retry &&
            !originalRequest.url?.includes("/auth/refresh") &&
            !originalRequest.url?.includes("/auth/login")
        ) {
            originalRequest._retry = true;

            try {
                await refreshApi.post("/auth/refresh");

                return api(originalRequest);
            } catch (refreshError) {
                return Promise.reject(refreshError);
            }
        }

        return Promise.reject(error);
    }
);

api.interceptors.response.use(
    (response) => response,
    async (error) => {
        const originalRequest = error.config;

        if (
            error.response?.status === 401 &&
            !originalRequest._retry &&
            !originalRequest.url?.includes("/auth/refresh") &&
            !originalRequest.url?.includes("/auth/login")
        ) {
            originalRequest._retry = true;

            try {
                await refreshApi.post("/auth/refresh");

                return api(originalRequest);
            } catch (refreshError) {
                return Promise.reject(refreshError);
            }
        }

        return Promise.reject(error);
    }
);

export default api;