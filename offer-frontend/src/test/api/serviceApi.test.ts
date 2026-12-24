import { beforeEach, describe, expect, it, vi } from "vitest";
import {
    createService,
    createServiceCategory,
    createServiceTax,
    createServiceUnit,
    deleteServiceCategory,
    getDefaultServiceTax,
    getServiceCategories,
    getServices,
    getServiceTaxes,
    getServiceUnits,
    updateCategory,
    updateDefaultServiceTax,
    updateService,
    updateServiceCategory,
    updateServiceTax,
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
            .mockResolvedValueOnce(makeResponse([{
                serviceId: 7,
                title: "Sprint",
                description: null,
                categoryId: 2,
                categoryName: "Design",
                taxId: 10,
                unitId: 6,
            }]));

        await expect(getServiceCategories()).resolves.toEqual([{ id: 2, name: "Design" }]);
        await expect(getServices()).resolves.toEqual([
            {
                serviceId: 7,
                title: "Sprint",
                description: null,
                categoryId: 2,
                categoryName: "Design",
                taxId: 10,
                unitId: 6,
            },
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

    it("submits service tax and unit associations for create and update", async () => {
        const service = {
            serviceId: 7,
            title: "Sprint",
            description: null,
            categoryId: 2,
            categoryName: "Design",
            taxId: 10,
            unitId: null,
        };
        mockFetch
            .mockResolvedValueOnce(makeResponse(service))
            .mockResolvedValueOnce(makeResponse(service))
            .mockResolvedValueOnce(makeResponse({ serviceId: 7, categoryId: null, categoryName: null }));

        const payload = { title: "Sprint", description: null, categoryId: 2, taxId: 10, unitId: null };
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

    it("handles taxes, units and default tax endpoints", async () => {
        mockFetch
            .mockResolvedValueOnce(makeResponse([{ id: 10, name: "TVA", rate: 20 }]))
            .mockResolvedValueOnce(makeResponse({ id: 11, name: null, rate: 5.5 }, 201))
            .mockResolvedValueOnce(makeResponse({ id: 10, name: "TVA standard", rate: 21 }))
            .mockResolvedValueOnce(makeResponse([{ id: 3, code: "J", label: "Jour" }]))
            .mockResolvedValueOnce(makeResponse({ id: 4, code: "H", label: "Heure" }, 201))
            .mockResolvedValueOnce(makeResponse({ taxId: 10 }))
            .mockResolvedValueOnce(makeResponse({ taxId: null }));

        await expect(getServiceTaxes()).resolves.toEqual([{ id: 10, name: "TVA", rate: 20 }]);
        await expect(createServiceTax({ name: null, rate: 5.5 })).resolves.toEqual({ id: 11, name: null, rate: 5.5 });
        await expect(updateServiceTax(10, { name: "TVA standard", rate: 21 })).resolves.toEqual({ id: 10, name: "TVA standard", rate: 21 });
        await expect(getServiceUnits()).resolves.toEqual([{ id: 3, code: "J", label: "Jour" }]);
        await expect(createServiceUnit({ code: "H", label: "Heure" })).resolves.toEqual({ id: 4, code: "H", label: "Heure" });
        await expect(getDefaultServiceTax()).resolves.toEqual({ taxId: 10 });
        await expect(updateDefaultServiceTax(null)).resolves.toEqual({ taxId: null });

        expect(mockFetch).toHaveBeenNthCalledWith(2, "http://test-api/api/services/taxes", expect.objectContaining({
            method: "POST",
            body: JSON.stringify({ name: null, rate: 5.5 }),
        }));
        expect(mockFetch).toHaveBeenNthCalledWith(3, "http://test-api/api/services/taxes/10", expect.objectContaining({
            method: "PUT",
            body: JSON.stringify({ name: "TVA standard", rate: 21 }),
        }));
        expect(mockFetch).toHaveBeenNthCalledWith(5, "http://test-api/api/services/units", expect.objectContaining({
            method: "POST",
            body: JSON.stringify({ code: "H", label: "Heure" }),
        }));
        expect(mockFetch).toHaveBeenNthCalledWith(7, "http://test-api/api/services/default-tax", expect.objectContaining({
            method: "PUT",
            body: JSON.stringify({ taxId: null }),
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
