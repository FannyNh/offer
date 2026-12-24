import { getAuth } from "firebase/auth";
import type {
    DefaultTaxResponse,
    ServiceCategory,
    ServiceCategoryAssignment,
    ServiceEditView,
    ServiceRequest,
    ServiceTax,
    ServiceUnit,
    TaxRequest,
    UnitRequest,
} from "@/types/offer";

const OFFER_API_URL = import.meta.env.VITE_API_OFFER_URL;

class ServiceApiError extends Error {
    constructor(
        message: string,
        public readonly status: number,
        public readonly backendCode?: string | number,
        public readonly backendError?: string,
        public readonly backendPath?: string,
    ) {
        const code = backendCode === undefined ? "" : ` [${backendCode}]`;
        const error = backendError && backendError !== message ? ` — ${backendError}` : "";
        const path = backendPath ? ` (endpoint: ${backendPath})` : "";
        super(`HTTP ${status}${code}${error}: ${message}${path}`);
        this.name = "ServiceApiError";
    }
}

interface BackendErrorBody {
    code?: unknown;
    errorCode?: unknown;
    error?: unknown;
    message?: unknown;
    detail?: unknown;
    title?: unknown;
    path?: unknown;
}

const isBackendErrorBody = (body: unknown): body is BackendErrorBody =>
    typeof body === "object" && body !== null;

const request = async <T,>(path: string, init: RequestInit = {}): Promise<T> => {
    const user = getAuth().currentUser;
    if (!user) {
        throw new Error("Vous devez être connecté pour effectuer cette action.");
    }
    const token = await user.getIdToken();
    const response = await fetch(`${OFFER_API_URL}${path}`, {
        ...init,
        headers: {
            "Content-Type": "application/json",
            ...init.headers,
            Authorization: `Bearer ${token}`,
        },
    });

    if (!response.ok) {
        const responseText = await response.text();
        let body: unknown;
        if (responseText) {
            try {
                body = JSON.parse(responseText);
            } catch {
                body = undefined;
            }
        }

        const payload = isBackendErrorBody(body) ? body : undefined;
        const backendError = typeof payload?.error === "string" ? payload.error : undefined;
        const message = (typeof payload?.message === "string" && payload.message)
            || (typeof payload?.detail === "string" && payload.detail)
            || (typeof payload?.title === "string" && payload.title)
            || (typeof body === "string" && body.trim())
            || backendError
            || (responseText && !response.headers.get("content-type")?.includes("text/html")
                ? responseText.trim()
                : undefined)
            || response.statusText
            || "Request failed";
        const backendCode = typeof payload?.code === "string" || typeof payload?.code === "number"
            ? payload.code
            : typeof payload?.errorCode === "string" || typeof payload?.errorCode === "number"
                ? payload.errorCode
                : undefined;
        const backendPath = typeof payload?.path === "string" ? payload.path : undefined;

        throw new ServiceApiError(message, response.status, backendCode, backendError, backendPath);
    }

    if (response.status === 204) {
        return undefined as T;
    }
    return response.json() as Promise<T>;
};

export const getServiceCategories = async (): Promise<ServiceCategory[]> => {
    const data = await request<{ categories: ServiceCategory[] }>("/api/service-categories");
    return data.categories;
};

export const createServiceCategory = (name: string): Promise<ServiceCategory> =>
    request("/api/service-categories", {
        method: "POST",
        body: JSON.stringify({ name }),
    });

export const updateCategory = (id: number, name: string): Promise<ServiceCategory> =>
    request(`/api/service-categories/${id}`, {
        method: "PUT",
        body: JSON.stringify({ name }),
    });

export const deleteServiceCategory = (id: number): Promise<void> =>
    request(`/api/service-categories/${id}`, { method: "DELETE" });

export const getServices = (): Promise<ServiceEditView[]> => request("/api/services");

export const createService = (service: ServiceRequest): Promise<ServiceEditView> =>
    request("/api/services", {
        method: "POST",
        body: JSON.stringify(service),
    });

export const updateService = (id: number, service: ServiceRequest): Promise<ServiceEditView> =>
    request(`/api/services/${id}`, {
        method: "PUT",
        body: JSON.stringify(service),
    });

export const updateServiceCategory = (
    serviceId: number,
    categoryId: number | null,
): Promise<ServiceCategoryAssignment> =>
    request(`/api/services/${serviceId}/category`, {
        method: "PATCH",
        body: JSON.stringify({ categoryId }),
    });

export const getServiceTaxes = (): Promise<ServiceTax[]> => request("/api/services/taxes");

export const createServiceTax = (payload: TaxRequest): Promise<ServiceTax> =>
    request("/api/services/taxes", {
        method: "POST",
        body: JSON.stringify(payload),
    });

export const updateServiceTax = (taxId: number, payload: TaxRequest): Promise<ServiceTax> =>
    request(`/api/services/taxes/${taxId}`, {
        method: "PUT",
        body: JSON.stringify(payload),
    });

export const getServiceUnits = (): Promise<ServiceUnit[]> => request("/api/services/units");

export const createServiceUnit = (payload: UnitRequest): Promise<ServiceUnit> =>
    request("/api/services/units", {
        method: "POST",
        body: JSON.stringify(payload),
    });

export const getDefaultServiceTax = (): Promise<DefaultTaxResponse> => request("/api/services/default-tax");

export const updateDefaultServiceTax = (taxId: number | null): Promise<DefaultTaxResponse> =>
    request("/api/services/default-tax", {
        method: "PUT",
        body: JSON.stringify({ taxId }),
    });
