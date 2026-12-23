import { beforeEach, describe, expect, it, vi } from "vitest";
import {
    createService,
    createServiceCategory,
    deleteServiceCategory,
    getServiceCategories,
    getServices,
    updateCategory,
    updateService,
    updateServiceCategory,
} from "@/api/serviceApi";

const mockFetch = vi.fn();
const mockGetIdToken = vi.fn().mockResolvedValue("test-token");

vi.mock("firebase/auth", () => ({
    getAuth: () => ({ currentUser: { getIdToken: mockGetIdToken } }),
}));

function makeResponse(body: unknown, status = 200): Response {
    const text = body === null ? "" : JSON.stringify(body);
    return {
        ok: status >= 200 && status < 300,
        status,
        statusText: status === 409 ? "Conflict" : status === 405 ? "Method Not Allowed" : "Bad Request",
        headers: new Headers({ "content-type": "application/json" }),
        text: () => Promise.resolve(text),
        json: () => Promise.resolve(body),
    } as Response;
}

beforeEach(() => {
    vi.stubGlobal("fetch", mockFetch);
    mockFetch.mockReset();
    mockGetIdToken.mockClear();
});

describe("service API", () => {
    it("loads categories and services using the authenticated API", async () => {
        mockFetch
            .mockResolvedValueOnce(makeResponse({ categories: [{ id: 2, name: "Design" }] }))
            .mockResolvedValueOnce(makeResponse([{ serviceId: 7, title: "Sprint", description: null, categoryId: 2, categoryName: "Design" }]));

        await expect(getServiceCategories()).resolves.toEqual([{ id: 2, name: "Design" }]);
        await expect(getServices()).resolves.toEqual([
            { serviceId: 7, title: "Sprint", description: null, categoryId: 2, categoryName: "Design" },
        ]);
        expect(mockFetch).toHaveBeenNthCalledWith(1, "http://test-api/api/service-categories", expect.objectContaining({
            headers: expect.objectContaining({ Authorization: "Bearer test-token" }),
        }));
        expect(mockFetch).toHaveBeenNthCalledWith(2, "http://test-api/api/services", expect.any(Object));
    });

    it("sends create and rename category requests", async () => {
        mockFetch
            .mockResolvedValueOnce(makeResponse({ id: 2, name: "Design" }, 201))
            .mockResolvedValueOnce(makeResponse({ id: 2, name: "Product design" }));

        await createServiceCategory("Design");
        await updateCategory(2, "Product design");

        expect(mockFetch).toHaveBeenNthCalledWith(1, "http://test-api/api/service-categories", expect.objectContaining({
            method: "POST",
            body: JSON.stringify({ name: "Design" }),
        }));
        expect(mockFetch).toHaveBeenNthCalledWith(2, "http://test-api/api/service-categories/2", expect.objectContaining({
            method: "PUT",
            body: JSON.stringify({ name: "Product design" }),
        }));
    });

    it("submits service category associations for create, update and category changes", async () => {
        const service = { serviceId: 7, title: "Sprint", description: null, categoryId: 2, categoryName: "Design" };
        mockFetch
            .mockResolvedValueOnce(makeResponse(service))
            .mockResolvedValueOnce(makeResponse(service))
            .mockResolvedValueOnce(makeResponse({ serviceId: 7, categoryId: null, categoryName: null }));

        const payload = { title: "Sprint", description: null, categoryId: 2 };
        await createService(payload);
        await updateService(7, payload);
        await updateServiceCategory(7, null);

        expect(mockFetch).toHaveBeenNthCalledWith(1, "http://test-api/api/services", expect.objectContaining({
            method: "POST",
            body: JSON.stringify(payload),
        }));
        expect(mockFetch).toHaveBeenNthCalledWith(2, "http://test-api/api/services/7", expect.objectContaining({
            method: "PUT",
            body: JSON.stringify(payload),
        }));
        expect(mockFetch).toHaveBeenNthCalledWith(3, "http://test-api/api/services/7/category", expect.objectContaining({
            method: "PATCH",
            body: JSON.stringify({ categoryId: null }),
        }));
    });

    it("deletes categories and surfaces server conflict messages", async () => {
        mockFetch.mockResolvedValueOnce(makeResponse(null, 204));
        await expect(deleteServiceCategory(2)).resolves.toBeUndefined();
        expect(mockFetch).toHaveBeenCalledWith("http://test-api/api/service-categories/2", expect.objectContaining({
            method: "DELETE",
        }));

        mockFetch.mockResolvedValueOnce(makeResponse({
            status: 409,
            code: "CATEGORY_IN_USE",
            error: "Conflict",
            message: "Service category is in use",
        }, 409));
        await expect(deleteServiceCategory(3)).rejects.toMatchObject({
            message: "HTTP 409 [CATEGORY_IN_USE] — Conflict: Service category is in use",
            status: 409,
            backendCode: "CATEGORY_IN_USE",
            backendError: "Conflict",
        });
    });

    it("reports HTTP status and backend error text when the body has no message field", async () => {
        mockFetch.mockResolvedValueOnce(makeResponse({
            status: 405,
            error: "Method Not Allowed",
            path: "/api/services",
        }, 405));
        await expect(getServices()).rejects.toMatchObject({
            message: "HTTP 405: Method Not Allowed (endpoint: /api/services)",
            status: 405,
        });
    });
});
