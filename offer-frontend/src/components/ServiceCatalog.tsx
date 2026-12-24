import { FormEvent, useCallback, useEffect, useRef, useState } from "react";
import {
    createService,
    createServiceCategory,
    createServiceTax,
    createServiceUnit,
    deleteServiceCategory,
    getDefaultServiceTax,
    getServiceCategories,
    getServiceTaxes,
    getServiceUnits,
    getServices,
    updateService,
    updateServiceTax,
    updateServiceCategory,
    updateCategory as renameServiceCategory,
} from "@/api/serviceApi";
import type { ServiceCategory, ServiceEditView, ServiceTax, ServiceUnit } from "@/types/offer";

type DialogState =
    | { type: "category"; mode: "create"; name: string }
    | { type: "category"; mode: "edit"; id: number; name: string }
    | { type: "tax"; id: number; name: string; rate: string }
    | { type: "delete-category"; id: number; name: string }
    | {
        type: "service";
        mode: "create";
        dialogInstanceId: number;
        title: string;
        description: string;
        categoryId: string;
        taxId: string;
        unitId: string;
        newTaxName: string;
        newTaxRate: string;
        newUnitCode: string;
        newUnitLabel: string;
    }
    | {
        type: "service";
        mode: "edit";
        id: number;
        dialogInstanceId: number;
        title: string;
        description: string;
        categoryId: string;
        taxId: string;
        unitId: string;
        newTaxName: string;
        newTaxRate: string;
        newUnitCode: string;
        newUnitLabel: string;
    };

type ServiceDialogState = Extract<DialogState, { type: "service" }>;

const panelClass = "rounded-xl border border-purple-200 bg-white p-5 shadow-sm dark:border-purple-700 dark:bg-purple-900";
const buttonClass = "rounded-lg bg-orange-500 px-4 py-2 font-semibold text-white hover:bg-orange-600 disabled:cursor-not-allowed disabled:opacity-60";
const secondaryButtonClass = "rounded-lg border border-purple-300 px-4 py-2 font-semibold text-purple-800 hover:bg-purple-100 dark:border-purple-600 dark:text-purple-100 dark:hover:bg-purple-800";
const fieldClass = "w-full rounded-lg border border-purple-300 bg-white px-3 py-2 text-purple-900 focus:outline-none focus:ring-2 focus:ring-orange-400 dark:border-purple-600 dark:bg-purple-800 dark:text-white";

const formatTaxLabel = (tax: ServiceTax): string => {
    const name = tax.name?.trim() ? tax.name : "Taxe sans nom";
    return `${name} (${tax.rate} %)`;
};

const formatUnitLabel = (unit: ServiceUnit): string => `${unit.label} (${unit.code})`;

const isSameServiceDialog = (left: ServiceDialogState, right: ServiceDialogState): boolean => {
    return left.dialogInstanceId === right.dialogInstanceId;
};

const ServiceCatalog = () => {
    const [categories, setCategories] = useState<ServiceCategory[]>([]);
    const [services, setServices] = useState<ServiceEditView[]>([]);
    const [taxes, setTaxes] = useState<ServiceTax[]>([]);
    const [units, setUnits] = useState<ServiceUnit[]>([]);
    const [defaultTaxId, setDefaultTaxId] = useState<number | null>(null);
    const [defaultTaxWarning, setDefaultTaxWarning] = useState("");
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState("");
    const [actionError, setActionError] = useState("");
    const [notice, setNotice] = useState("");
    const [dialog, setDialog] = useState<DialogState | null>(null);
    const [saving, setSaving] = useState(false);
    const [savingInlineTaxCount, setSavingInlineTaxCount] = useState(0);
    const [savingInlineUnitCount, setSavingInlineUnitCount] = useState(0);
    const [savingServiceIds, setSavingServiceIds] = useState<Set<number>>(() => new Set());
    const dialogPanelRef = useRef<HTMLElement>(null);
    const previousDialogFocusKey = useRef<string | null>(null);
    const serviceDialogInstanceRef = useRef(0);

    const dialogFocusKey = dialog === null
        ? null
        : dialog.type === "delete-category"
            ? `delete-category:${dialog.id}`
            : dialog.type === "tax"
                ? `tax:${dialog.id}`
                : `${dialog.type}:${dialog.mode}:${dialog.mode === "edit" ? dialog.id : "new"}`;
    const savingInlineTax = savingInlineTaxCount > 0;
    const savingInlineUnit = savingInlineUnitCount > 0;

    const loadCatalog = useCallback(async () => {
        setLoading(true);
        setLoadError("");
        setDefaultTaxWarning("");
        try {
            const [nextCategories, nextServices, nextTaxes, nextUnits, nextDefaultTax] = await Promise.all([
                getServiceCategories(),
                getServices(),
                getServiceTaxes(),
                getServiceUnits(),
                getDefaultServiceTax(),
            ]);
            setCategories(nextCategories);
            setServices(nextServices);
            setTaxes(nextTaxes);
            setUnits(nextUnits);
            if (nextDefaultTax.taxId !== null && (typeof nextDefaultTax.taxId !== "number" || !Number.isInteger(nextDefaultTax.taxId))) {
                throw new Error("Réponse invalide pour la taxe par défaut.");
            }
            if (nextDefaultTax.taxId !== null && !nextTaxes.some(tax => tax.id === nextDefaultTax.taxId)) {
                setDefaultTaxId(null);
                setDefaultTaxWarning(`La taxe par défaut configurée (ID ${nextDefaultTax.taxId}) n'est plus disponible. Sélectionnez une taxe pour ce service.`);
            } else {
                setDefaultTaxId(nextDefaultTax.taxId);
            }
        } catch (error) {
            setLoadError(error instanceof Error ? error.message : "Impossible de charger le catalogue.");
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        void loadCatalog();
    }, [loadCatalog]);

    useEffect(() => {
        if (dialogFocusKey === null) {
            previousDialogFocusKey.current = null;
            return;
        }
        if (previousDialogFocusKey.current === dialogFocusKey) return;

        previousDialogFocusKey.current = dialogFocusKey;
        dialogPanelRef.current?.querySelector<HTMLElement>("input, button, select, textarea")?.focus();
    }, [dialogFocusKey]);

    const openCreateCategory = () => {
        setActionError("");
        setDialog({ type: "category", mode: "create", name: "" });
    };

    const openEditCategory = (category: ServiceCategory) => {
        setActionError("");
        setDialog({ type: "category", mode: "edit", id: category.id, name: category.name });
    };

    const openCreateService = () => {
        setActionError("");
        const dialogInstanceId = serviceDialogInstanceRef.current + 1;
        serviceDialogInstanceRef.current = dialogInstanceId;
        setDialog({
            type: "service",
            mode: "create",
            dialogInstanceId,
            title: "",
            description: "",
            categoryId: "",
            taxId: defaultTaxId === null ? "" : String(defaultTaxId),
            unitId: "",
            newTaxName: "",
            newTaxRate: "",
            newUnitCode: "",
            newUnitLabel: "",
        });
    };

    const openEditTax = (tax: ServiceTax) => {
        setActionError("");
        setDialog({
            type: "tax",
            id: tax.id,
            name: tax.name ?? "",
            rate: String(tax.rate),
        });
    };

    const openEditService = (service: ServiceEditView) => {
        setActionError("");
        const dialogInstanceId = serviceDialogInstanceRef.current + 1;
        serviceDialogInstanceRef.current = dialogInstanceId;
        setDialog({
            type: "service",
            mode: "edit",
            id: service.serviceId,
            dialogInstanceId,
            title: service.title,
            description: service.description ?? "",
            categoryId: service.categoryId === null ? "" : String(service.categoryId),
            taxId: service.taxId === null ? "" : String(service.taxId),
            unitId: service.unitId === null ? "" : String(service.unitId),
            newTaxName: "",
            newTaxRate: "",
            newUnitCode: "",
            newUnitLabel: "",
        });
    };

    const handleCategorySubmit = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        if (dialog?.type !== "category") return;
        const name = dialog.name.trim();
        if (!name) {
            setActionError("Le nom de la catégorie est obligatoire.");
            return;
        }

        setSaving(true);
        setActionError("");
        try {
            if (dialog.mode === "create") {
                const created = await createServiceCategory(name);
                setCategories(current => [...current, created]);
                setNotice("Catégorie créée.");
            } else {
                const updated = await renameServiceCategory(dialog.id, name);
                setCategories(current => current.map(category => category.id === updated.id ? updated : category));
                setServices(current => current.map(service => service.categoryId === updated.id
                    ? { ...service, categoryName: updated.name }
                    : service));
                setNotice("Catégorie modifiée.");
            }
            setDialog(null);
        } catch (error) {
            setActionError(error instanceof Error ? error.message : "Impossible d'enregistrer la catégorie.");
        } finally {
            setSaving(false);
        }
    };

    const handleCategoryDelete = async () => {
        if (dialog?.type !== "delete-category") return;
        setSaving(true);
        setActionError("");
        try {
            await deleteServiceCategory(dialog.id);
            setCategories(current => current.filter(category => category.id !== dialog.id));
            setNotice("Catégorie supprimée.");
            setDialog(null);
        } catch (error) {
            setActionError(error instanceof Error ? error.message : "Impossible de supprimer la catégorie.");
        } finally {
            setSaving(false);
        }
    };

    const handleTaxSubmit = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        if (dialog?.type !== "tax") return;
        const rate = Number(dialog.rate);
        if (!dialog.rate.trim() || Number.isNaN(rate)) {
            setActionError("Le taux de taxe est obligatoire.");
            return;
        }
        if (rate < 0) {
            setActionError("Le taux de taxe doit être positif.");
            return;
        }

        setSaving(true);
        setActionError("");
        try {
            const updated = await updateServiceTax(dialog.id, {
                name: dialog.name.trim() || null,
                rate,
            });
            setTaxes(current => current.map(tax => tax.id === updated.id ? updated : tax));
            setNotice("Taxe modifiée. La mise à jour s'applique à tous les services qui utilisent cette taxe.");
            setDialog(null);
        } catch (error) {
            setActionError(error instanceof Error ? error.message : "Impossible de modifier la taxe.");
        } finally {
            setSaving(false);
        }
    };

    const handleInlineTaxCreate = async () => {
        if (dialog?.type !== "service") return;
        const sourceDialog = dialog;
        const rate = Number(dialog.newTaxRate);
        if (!dialog.newTaxRate.trim() || Number.isNaN(rate)) {
            setActionError("Le taux de taxe est obligatoire.");
            return;
        }
        if (rate < 0) {
            setActionError("Le taux de taxe doit être positif.");
            return;
        }

        setSavingInlineTaxCount(current => current + 1);
        setActionError("");
        try {
            const created = await createServiceTax({
                name: dialog.newTaxName.trim() || null,
                rate,
            });
            setTaxes(current => current.some(tax => tax.id === created.id) ? current : [...current, created]);
            setDialog(current => {
                if (current?.type !== "service" || !isSameServiceDialog(current, sourceDialog)) return current;
                return {
                    ...current,
                    taxId: String(created.id),
                    newTaxName: "",
                    newTaxRate: "",
                };
            });
            setNotice("Taxe créée et sélectionnée.");
        } catch (error) {
            setActionError(error instanceof Error ? error.message : "Impossible de créer la taxe.");
        } finally {
            setSavingInlineTaxCount(current => Math.max(0, current - 1));
        }
    };

    const handleInlineUnitCreate = async () => {
        if (dialog?.type !== "service") return;
        const sourceDialog = dialog;
        const code = dialog.newUnitCode.trim();
        const label = dialog.newUnitLabel.trim();
        if (!code || !label) {
            setActionError("Le code et le libellé de l'unité sont obligatoires.");
            return;
        }

        setSavingInlineUnitCount(current => current + 1);
        setActionError("");
        try {
            const created = await createServiceUnit({ code, label });
            setUnits(current => current.some(unit => unit.id === created.id) ? current : [...current, created]);
            setDialog(current => {
                if (current?.type !== "service" || !isSameServiceDialog(current, sourceDialog)) return current;
                return {
                    ...current,
                    unitId: String(created.id),
                    newUnitCode: "",
                    newUnitLabel: "",
                };
            });
            setNotice("Unité créée et sélectionnée.");
        } catch (error) {
            setActionError(error instanceof Error ? error.message : "Impossible de créer l'unité.");
        } finally {
            setSavingInlineUnitCount(current => Math.max(0, current - 1));
        }
    };

    const handleServiceSubmit = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        if (dialog?.type !== "service") return;
        const title = dialog.title.trim();
        if (!title) {
            setActionError("Le nom du service est obligatoire.");
            return;
        }
        if (!dialog.taxId) {
            setActionError("La taxe est obligatoire.");
            return;
        }

        const parsedTaxId = Number(dialog.taxId);
        if (!taxes.some(tax => tax.id === parsedTaxId)) {
            setActionError("La taxe sélectionnée est invalide.");
            return;
        }
        const parsedUnitId = dialog.unitId === "" ? null : Number(dialog.unitId);
        if (parsedUnitId !== null && !units.some(unit => unit.id === parsedUnitId)) {
            setActionError("L'unité sélectionnée est invalide.");
            return;
        }

        const payload = {
            title,
            description: dialog.description.trim() || null,
            categoryId: dialog.categoryId === "" ? null : Number(dialog.categoryId),
            taxId: parsedTaxId,
            unitId: parsedUnitId,
        };
        setSaving(true);
        setActionError("");
        try {
            const saved = dialog.mode === "create"
                ? await createService(payload)
                : await updateService(dialog.id, payload);
            setServices(current => dialog.mode === "create"
                ? [...current, saved]
                : current.map(service => service.serviceId === saved.serviceId ? saved : service));
            setNotice(dialog.mode === "create" ? "Service créé." : "Service modifié.");
            setDialog(null);
        } catch (error) {
            setActionError(error instanceof Error ? error.message : "Impossible d'enregistrer le service.");
        } finally {
            setSaving(false);
        }
    };

    const handleServiceCategoryChange = async (service: ServiceEditView, categoryId: number | null) => {
        setActionError("");
        setSavingServiceIds(current => new Set(current).add(service.serviceId));
        try {
            const updated = await updateServiceCategory(service.serviceId, categoryId);
            setServices(current => current.map(item => item.serviceId === updated.serviceId ? {
                ...item,
                categoryId: updated.categoryId,
                categoryName: updated.categoryName,
            } : item));
            setNotice("Catégorie du service modifiée.");
        } catch (error) {
            setActionError(error instanceof Error ? error.message : "Impossible de modifier la catégorie du service.");
        } finally {
            setSavingServiceIds(current => {
                const next = new Set(current);
                next.delete(service.serviceId);
                return next;
            });
        }
    };

    return (
        <section className="mt-8 space-y-6" aria-labelledby="catalog-title">
            <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                    <h2 id="catalog-title" className="text-2xl font-bold text-purple-900 dark:text-purple-100">Catalogue</h2>
                    <p className="mt-1 text-sm text-purple-700 dark:text-purple-200">
                        Gérez vos catégories et vos services enregistrés.
                    </p>
                </div>
                <div className="flex flex-wrap gap-2">
                    <button className={secondaryButtonClass} onClick={openCreateCategory} type="button">
                        + Créer une catégorie
                    </button>
                    <button className={buttonClass} onClick={openCreateService} type="button">
                        + Créer un service
                    </button>
                </div>
            </div>

            {notice && <p className="text-sm text-green-700 dark:text-green-300" role="status">{notice}</p>}
            {actionError && !dialog && <p className="text-sm text-red-700 dark:text-red-300" role="alert">{actionError}</p>}
            {loading ? (
                <p className="text-purple-700 dark:text-purple-200" role="status">Chargement du catalogue...</p>
            ) : loadError ? (
                <div className={panelClass}>
                    <p className="mb-3 text-red-700 dark:text-red-300" role="alert">{loadError}</p>
                    <button type="button" className={secondaryButtonClass} onClick={() => void loadCatalog()}>Réessayer</button>
                </div>
            ) : (
                <div className="grid gap-6 lg:grid-cols-2">
                    <section className={panelClass} aria-labelledby="categories-title">
                        <h3 id="categories-title" className="mb-3 text-lg font-semibold">Catégories</h3>
                        {categories.length === 0 ? (
                            <p className="text-sm text-purple-700 dark:text-purple-200">Aucune catégorie. Créez-en une pour classer vos services.</p>
                        ) : (
                            <ul className="space-y-2">
                                {categories.map(category => (
                                    <li key={category.id} className="flex items-center justify-between gap-3 rounded-lg border border-purple-100 p-3 dark:border-purple-700">
                                        <span className="break-words font-medium">{category.name}</span>
                                        <div className="flex shrink-0 gap-2">
                                            <button type="button" className={secondaryButtonClass} onClick={() => openEditCategory(category)} aria-label={`Modifier ${category.name}`}>Modifier</button>
                                            <button
                                                type="button"
                                                className="rounded-lg border border-red-300 px-3 py-2 font-semibold text-red-700 hover:bg-red-50 dark:border-red-700 dark:text-red-300 dark:hover:bg-red-950"
                                                onClick={() => {
                                                    setActionError("");
                                                    setDialog({ type: "delete-category", id: category.id, name: category.name });
                                                }}
                                                aria-label={`Supprimer ${category.name}`}
                                            >
                                                Supprimer
                                            </button>
                                        </div>
                                    </li>
                                ))}
                            </ul>
                        )}
                    </section>

                    <section className={panelClass} aria-labelledby="taxes-title">
                        <h3 id="taxes-title" className="mb-3 text-lg font-semibold">Taxes</h3>
                        <p className="mb-3 text-sm text-purple-700 dark:text-purple-200">
                            Une taxe est partagée : toute modification impacte tous les services qui l&apos;utilisent.
                            La taxe par défaut reste inchangée.
                        </p>
                        {taxes.length === 0 ? (
                            <p className="text-sm text-purple-700 dark:text-purple-200">Aucune taxe enregistrée.</p>
                        ) : (
                            <ul className="space-y-2">
                                {taxes.map(tax => (
                                    <li key={tax.id} className="flex items-center justify-between gap-3 rounded-lg border border-purple-100 p-3 dark:border-purple-700">
                                        <span className="break-words font-medium">{formatTaxLabel(tax)}</span>
                                        <button
                                            type="button"
                                            className={secondaryButtonClass}
                                            onClick={() => openEditTax(tax)}
                                            aria-label={`Modifier taxe ${formatTaxLabel(tax)}`}
                                        >
                                            Modifier
                                        </button>
                                    </li>
                                ))}
                            </ul>
                        )}
                    </section>

                    <section className={panelClass} aria-labelledby="services-title">
                        <h3 id="services-title" className="mb-3 text-lg font-semibold">Services</h3>
                        {services.length === 0 ? (
                            <p className="text-sm text-purple-700 dark:text-purple-200">Aucun service enregistré.</p>
                        ) : (
                            <ul className="space-y-3">
                                {services.map(service => {
                                    const serviceTax = service.taxId === null ? null : taxes.find(tax => tax.id === service.taxId);
                                    const serviceUnit = service.unitId === null ? null : units.find(unit => unit.id === service.unitId);
                                    return (
                                        <li key={service.serviceId} className="rounded-lg border border-purple-100 p-3 dark:border-purple-700">
                                            <div className="flex items-start justify-between gap-3">
                                                <div>
                                                    <h4 className="font-semibold">{service.title}</h4>
                                                    {service.description && <p className="mt-1 text-sm text-purple-700 dark:text-purple-200">{service.description}</p>}
                                                    <p className="mt-2 text-xs text-purple-700 dark:text-purple-200">
                                                        Taxe : {serviceTax ? formatTaxLabel(serviceTax) : "Non définie (service historique)"}
                                                    </p>
                                                    <p className="text-xs text-purple-700 dark:text-purple-200">
                                                        Unité : {serviceUnit ? formatUnitLabel(serviceUnit) : "Aucune"}
                                                    </p>
                                                </div>
                                                <button type="button" className={secondaryButtonClass} onClick={() => openEditService(service)} aria-label={`Modifier ${service.title}`}>
                                                    Modifier
                                                </button>
                                            </div>
                                            <label className="mt-3 block text-sm font-medium" htmlFor={`service-category-${service.serviceId}`}>Catégorie</label>
                                            <select
                                                id={`service-category-${service.serviceId}`}
                                                className={`${fieldClass} mt-1`}
                                                value={service.categoryId ?? ""}
                                                disabled={savingServiceIds.has(service.serviceId)}
                                                onChange={event => void handleServiceCategoryChange(service, event.target.value ? Number(event.target.value) : null)}
                                            >
                                                <option value="">Sans catégorie</option>
                                                {categories.map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
                                            </select>
                                        </li>
                                    );
                                })}
                            </ul>
                        )}
                    </section>
                </div>
            )}

            {dialog && (
                <div
                    className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
                    onMouseDown={event => {
                        if (event.target === event.currentTarget && !saving && !savingInlineTax && !savingInlineUnit) setDialog(null);
                    }}
                >
                    <section
                        role="dialog"
                        aria-modal="true"
                        aria-labelledby="catalog-dialog-title"
                        ref={dialogPanelRef}
                        tabIndex={-1}
                        onKeyDown={event => {
                            if (event.key === "Escape" && !saving && !savingInlineTax && !savingInlineUnit) setDialog(null);
                        }}
                        className="w-full max-w-lg rounded-xl bg-white p-6 text-purple-900 shadow-xl dark:bg-purple-900 dark:text-purple-100"
                    >
                        {dialog.type === "delete-category" ? (
                            <>
                                <h3 id="catalog-dialog-title" className="text-xl font-bold">Supprimer la catégorie</h3>
                                <p className="mt-3">
                                    Voulez-vous supprimer « {dialog.name} » ? Une catégorie utilisée par un service ne peut pas être supprimée.
                                </p>
                                {actionError && <p className="mt-3 text-sm text-red-700 dark:text-red-300" role="alert">{actionError}</p>}
                                <div className="mt-6 flex justify-end gap-2">
                                    <button type="button" className={secondaryButtonClass} onClick={() => setDialog(null)} disabled={saving}>Annuler</button>
                                    <button type="button" className="rounded-lg bg-red-600 px-4 py-2 font-semibold text-white hover:bg-red-700 disabled:opacity-60" onClick={() => void handleCategoryDelete()} disabled={saving}>
                                        {saving ? "Suppression..." : "Confirmer la suppression"}
                                    </button>
                                </div>
                            </>
                        ) : dialog.type === "category" ? (
                            <form noValidate onSubmit={event => void handleCategorySubmit(event)}>
                                <h3 id="catalog-dialog-title" className="text-xl font-bold">{dialog.mode === "create" ? "Créer une catégorie" : "Modifier la catégorie"}</h3>
                                <label className="mt-4 block text-sm font-semibold" htmlFor="category-name">Nom</label>
                                <input
                                    autoFocus
                                    id="category-name"
                                    className={`${fieldClass} mt-1`}
                                    value={dialog.name}
                                    maxLength={255}
                                    required
                                    onChange={event => setDialog({ ...dialog, name: event.target.value })}
                                />
                                {actionError && <p className="mt-2 text-sm text-red-700 dark:text-red-300" role="alert">{actionError}</p>}
                                <div className="mt-6 flex justify-end gap-2">
                                    <button type="button" className={secondaryButtonClass} onClick={() => setDialog(null)} disabled={saving}>Annuler</button>
                                    <button type="submit" className={buttonClass} disabled={saving}>{saving ? "Enregistrement..." : "Enregistrer"}</button>
                                </div>
                            </form>
                        ) : dialog.type === "tax" ? (
                            <form noValidate onSubmit={event => void handleTaxSubmit(event)}>
                                <h3 id="catalog-dialog-title" className="text-xl font-bold">Modifier la taxe</h3>
                                <p className="mt-2 text-sm text-purple-700 dark:text-purple-200">
                                    Cette taxe est partagée : les services liés utiliseront immédiatement cette mise à jour.
                                    La taxe par défaut n&apos;est pas modifiée.
                                </p>
                                <label className="mt-4 block text-sm font-semibold" htmlFor="tax-name">Nom (optionnel)</label>
                                <input
                                    autoFocus
                                    id="tax-name"
                                    className={`${fieldClass} mt-1`}
                                    value={dialog.name}
                                    maxLength={255}
                                    onChange={event => setDialog({ ...dialog, name: event.target.value })}
                                />
                                <label className="mt-4 block text-sm font-semibold" htmlFor="tax-rate">Taux (%)</label>
                                <input
                                    id="tax-rate"
                                    className={`${fieldClass} mt-1`}
                                    type="number"
                                    min="0"
                                    step="0.01"
                                    value={dialog.rate}
                                    onChange={event => setDialog({ ...dialog, rate: event.target.value })}
                                    required
                                />
                                {actionError && <p className="mt-2 text-sm text-red-700 dark:text-red-300" role="alert">{actionError}</p>}
                                <div className="mt-6 flex justify-end gap-2">
                                    <button type="button" className={secondaryButtonClass} onClick={() => setDialog(null)} disabled={saving}>Annuler</button>
                                    <button type="submit" className={buttonClass} disabled={saving}>{saving ? "Enregistrement..." : "Enregistrer"}</button>
                                </div>
                            </form>
                        ) : (
                            <form noValidate onSubmit={event => void handleServiceSubmit(event)}>
                                <h3 id="catalog-dialog-title" className="text-xl font-bold">{dialog.mode === "create" ? "Créer un service" : "Modifier le service"}</h3>
                                <label className="mt-4 block text-sm font-semibold" htmlFor="service-title">Nom</label>
                                <input
                                    autoFocus
                                    id="service-title"
                                    className={`${fieldClass} mt-1`}
                                    value={dialog.title}
                                    maxLength={255}
                                    required
                                    onChange={event => setDialog({ ...dialog, title: event.target.value })}
                                />
                                <label className="mt-4 block text-sm font-semibold" htmlFor="service-description">Description</label>
                                <textarea
                                    id="service-description"
                                    className={`${fieldClass} mt-1`}
                                    rows={3}
                                    value={dialog.description}
                                    onChange={event => setDialog({ ...dialog, description: event.target.value })}
                                />
                                <label className="mt-4 block text-sm font-semibold" htmlFor="service-category">Catégorie</label>
                                <select
                                    id="service-category"
                                    className={`${fieldClass} mt-1`}
                                    value={dialog.categoryId}
                                    onChange={event => setDialog({ ...dialog, categoryId: event.target.value })}
                                >
                                    <option value="">Sans catégorie</option>
                                    {categories.map(category => <option key={category.id} value={category.id}>{category.name}</option>)}
                                </select>

                                <label className="mt-4 block text-sm font-semibold" htmlFor="service-tax">Taxe</label>
                                <select
                                    id="service-tax"
                                    className={`${fieldClass} mt-1`}
                                    value={dialog.taxId}
                                    onChange={event => setDialog({ ...dialog, taxId: event.target.value })}
                                >
                                    <option value="">Sélectionner une taxe</option>
                                    {taxes.map(tax => <option key={tax.id} value={tax.id}>{formatTaxLabel(tax)}</option>)}
                                </select>
                                {dialog.mode === "create" && defaultTaxWarning && !dialog.taxId && (
                                    <p className="mt-2 text-sm text-amber-700 dark:text-amber-300" role="alert">{defaultTaxWarning}</p>
                                )}

                                <fieldset className="mt-3 rounded-lg border border-purple-200 p-3 dark:border-purple-700">
                                    <legend className="px-1 text-sm font-semibold">Créer une taxe</legend>
                                    <div className="grid gap-2 md:grid-cols-2">
                                        <div>
                                            <label className="block text-sm" htmlFor="inline-tax-name">Nom (optionnel)</label>
                                            <input
                                                id="inline-tax-name"
                                                className={`${fieldClass} mt-1`}
                                                value={dialog.newTaxName}
                                                onChange={event => setDialog({ ...dialog, newTaxName: event.target.value })}
                                            />
                                        </div>
                                        <div>
                                            <label className="block text-sm" htmlFor="inline-tax-rate">Taux (%)</label>
                                            <input
                                                id="inline-tax-rate"
                                                className={`${fieldClass} mt-1`}
                                                type="number"
                                                min="0"
                                                step="0.01"
                                                value={dialog.newTaxRate}
                                                onChange={event => setDialog({ ...dialog, newTaxRate: event.target.value })}
                                            />
                                        </div>
                                    </div>
                                    <button
                                        type="button"
                                        className="mt-3 rounded-lg border border-purple-300 px-3 py-2 font-semibold text-purple-800 hover:bg-purple-100 disabled:opacity-60 dark:border-purple-600 dark:text-purple-100 dark:hover:bg-purple-800"
                                        onClick={() => void handleInlineTaxCreate()}
                                        disabled={savingInlineTax}
                                    >
                                        {savingInlineTax ? "Création taxe..." : "Créer cette taxe"}
                                    </button>
                                </fieldset>

                                <label className="mt-4 block text-sm font-semibold" htmlFor="service-unit">Unité (optionnel)</label>
                                <select
                                    id="service-unit"
                                    className={`${fieldClass} mt-1`}
                                    value={dialog.unitId}
                                    onChange={event => setDialog({ ...dialog, unitId: event.target.value })}
                                >
                                    <option value="">Aucune unité</option>
                                    {units.map(unit => <option key={unit.id} value={unit.id}>{formatUnitLabel(unit)}</option>)}
                                </select>

                                <fieldset className="mt-3 rounded-lg border border-purple-200 p-3 dark:border-purple-700">
                                    <legend className="px-1 text-sm font-semibold">Créer une unité</legend>
                                    <div className="grid gap-2 md:grid-cols-2">
                                        <div>
                                            <label className="block text-sm" htmlFor="inline-unit-code">Code</label>
                                            <input
                                                id="inline-unit-code"
                                                className={`${fieldClass} mt-1`}
                                                value={dialog.newUnitCode}
                                                onChange={event => setDialog({ ...dialog, newUnitCode: event.target.value })}
                                            />
                                        </div>
                                        <div>
                                            <label className="block text-sm" htmlFor="inline-unit-label">Libellé</label>
                                            <input
                                                id="inline-unit-label"
                                                className={`${fieldClass} mt-1`}
                                                value={dialog.newUnitLabel}
                                                onChange={event => setDialog({ ...dialog, newUnitLabel: event.target.value })}
                                            />
                                        </div>
                                    </div>
                                    <button
                                        type="button"
                                        className="mt-3 rounded-lg border border-purple-300 px-3 py-2 font-semibold text-purple-800 hover:bg-purple-100 disabled:opacity-60 dark:border-purple-600 dark:text-purple-100 dark:hover:bg-purple-800"
                                        onClick={() => void handleInlineUnitCreate()}
                                        disabled={savingInlineUnit}
                                    >
                                        {savingInlineUnit ? "Création unité..." : "Créer cette unité"}
                                    </button>
                                </fieldset>

                                {actionError && <p className="mt-2 text-sm text-red-700 dark:text-red-300" role="alert">{actionError}</p>}
                                <div className="mt-6 flex justify-end gap-2">
                                    <button type="button" className={secondaryButtonClass} onClick={() => setDialog(null)} disabled={saving}>Annuler</button>
                                    <button type="submit" className={buttonClass} disabled={saving}>{saving ? "Enregistrement..." : "Enregistrer"}</button>
                                </div>
                            </form>
                        )}
                    </section>
                </div>
            )}
        </section>
    );
};

export default ServiceCatalog;
