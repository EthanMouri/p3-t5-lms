import { afterEach, describe, expect, it, vi } from "vitest";

afterEach(() => {
    vi.restoreAllMocks();
    vi.unstubAllEnvs();
    vi.resetModules();
});

describe("API base URL configuration", () => {
    it("uses the local API proxy when VITE_API_URL is a Windows filesystem path", async () => {
        vi.stubEnv("VITE_API_URL", "C:\\Users\\Developer\\project");
        const warning = vi.spyOn(console, "warn").mockImplementation(() => undefined);

        const { default: api } = await import("./axios");

        expect(api.defaults.baseURL).toBe("/api");
        expect(warning).toHaveBeenCalledWith(
            "Invalid VITE_API_URL; expected an absolute HTTP(S) URL or a relative path. Using /api.",
        );
    });

    it("preserves a valid absolute API URL", async () => {
        vi.stubEnv("VITE_API_URL", "https://api.example.test");

        const { default: api } = await import("./axios");

        expect(api.defaults.baseURL).toBe("https://api.example.test");
    });
});
