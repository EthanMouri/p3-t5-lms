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

const refreshApi = axios.create({ withCredentials: true });
let refreshInFlight: Promise<unknown> | undefined;

api.interceptors.response.use(
    (response) => response,
    async (error) => {
        const request = error.config;
        if (!request || error.response?.status !== 401 || request._retry ||
            /\/auth\/(login|register|refresh|logout)(?:[/?#]|$)/.test(request.url ?? "")) {
            return Promise.reject(error);
        }
        request._retry = true;
        try {
            if (!refreshInFlight) {
                refreshInFlight = refreshApi.post("/auth/refresh", undefined, {
                    baseURL: request.baseURL ?? api.defaults.baseURL,
                    proxy: api.defaults.proxy,
                }).finally(() => { refreshInFlight = undefined; });
            }
            await refreshInFlight;
            return api(request);
        } catch {
            // Preserve the original API status rather than a refresh transport error.
            return Promise.reject(error);
        }
    }
);

export default api;
