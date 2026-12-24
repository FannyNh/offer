export interface NewOffer {
    name: string;
    title: string;
    description: string;
    userId: number | undefined;
}

export interface OfferVersion {
    name: string | null;
    title: string | null;
    description: string | null;
    versionNumber: number;
}

export interface ServiceCategory {
    id: number;
    name: string;
}

export interface ServiceTax {
    id: number;
    name: string | null;
    rate: number;
}

export interface ServiceUnit {
    id: number;
    code: string;
    label: string;
}

export interface DefaultTaxResponse {
    taxId: number | null;
}

export interface TaxRequest {
    name: string | null;
    rate: number;
}

export interface UnitRequest {
    code: string;
    label: string;
}

export interface ServiceEditView {
    serviceId: number;
    title: string;
    description: string | null;
    categoryId: number | null;
    categoryName: string | null;
    taxId: number | null;
    unitId: number | null;
}

export interface ServiceRequest {
    title: string;
    description: string | null;
    categoryId: number | null;
    taxId: number;
    unitId: number | null;
}

export interface ServiceCategoryAssignment {
    serviceId: number;
    categoryId: number | null;
    categoryName: string | null;
}

export interface OfferEditView {
    id: number;
    userId: number;
    version: OfferVersion;
    services?: ServiceEditView[];
}
