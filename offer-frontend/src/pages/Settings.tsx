import { FormEvent, useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
    createServiceTax,
    getDefaultServiceTax,
    getServiceTaxes,
    updateDefaultServiceTax,
} from "@/api/serviceApi";
import type { ServiceTax } from "@/types/offer";

const panelClass = "rounded-xl border border-purple-200 bg-white p-5 shadow-sm dark:border-purple-700 dark:bg-purple-900";
const buttonClass = "rounded-lg bg-orange-500 px-4 py-2 font-semibold text-white hover:bg-orange-600 disabled:cursor-not-allowed disabled:opacity-60";
const secondaryButtonClass = "rounded-lg border border-purple-300 px-4 py-2 font-semibold text-purple-800 hover:bg-purple-100 dark:border-purple-600 dark:text-purple-100 dark:hover:bg-purple-800";
const fieldClass = "w-full rounded-lg border border-purple-300 bg-white px-3 py-2 text-purple-900 focus:outline-none focus:ring-2 focus:ring-orange-400 dark:border-purple-600 dark:bg-purple-800 dark:text-white";

const formatTaxLabel = (tax: ServiceTax): string => {
    const name = tax.name?.trim() ? tax.name : "Taxe sans nom";
    return `${name} (${tax.rate} %)`;
};

const unavailableDefaultTaxPrefix = "__unavailable__:";

const toUnavailableDefaultTaxValue = (taxId: number): string => `${unavailableDefaultTaxPrefix}${taxId}`;

const parseUnavailableDefaultTaxValue = (value: string): number | null => {
    if (!value.startsWith(unavailableDefaultTaxPrefix)) return null;
    const parsedId = Number(value.slice(unavailableDefaultTaxPrefix.length));
    return Number.isInteger(parsedId) ? parsedId : null;
};

const Settings = () => {
    const navigate = useNavigate();
    const [taxes, setTaxes] = useState<ServiceTax[]>([]);
    const [selectedTaxId, setSelectedTaxId] = useState("");
    const [newTaxName, setNewTaxName] = useState("");
    const [newTaxRate, setNewTaxRate] = useState("");
    const [loading, setLoading] = useState(true);
    const [loadError, setLoadError] = useState("");
    const [savingDefault, setSavingDefault] = useState(false);
    const [savingTax, setSavingTax] = useState(false);
    const [defaultError, setDefaultError] = useState("");
    const [createError, setCreateError] = useState("");
    const [defaultWarning, setDefaultWarning] = useState("");
    const [notice, setNotice] = useState("");

    const loadSettings = useCallback(async () => {
        setLoading(true);
        setLoadError("");
        setDefaultWarning("");
        try {
            const [loadedTaxes, defaultTax] = await Promise.all([
                getServiceTaxes(),
                getDefaultServiceTax(),
            ]);
            setTaxes(loadedTaxes);
            if (defaultTax.taxId !== null && (typeof defaultTax.taxId !== "number" || !Number.isInteger(defaultTax.taxId))) {
                throw new Error("Réponse invalide pour la taxe par défaut.");
            }
            if (defaultTax.taxId !== null && !loadedTaxes.some(tax => tax.id === defaultTax.taxId)) {
                setSelectedTaxId(toUnavailableDefaultTaxValue(defaultTax.taxId));
                setDefaultWarning(`Taxe par défaut indisponible (ID ${defaultTax.taxId}) : valeur héritée conservée. Choisissez une taxe existante ou “Aucune taxe par défaut” pour la remplacer.`);
            } else {
                setSelectedTaxId(defaultTax.taxId === null ? "" : String(defaultTax.taxId));
            }
        } catch (error) {
            setLoadError(error instanceof Error ? error.message : "Impossible de charger les paramètres.");
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        void loadSettings();
    }, [loadSettings]);

    const handleSaveDefault = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        setSavingDefault(true);
        setDefaultError("");
        setDefaultWarning("");
        setNotice("");
        try {
            const unavailableTaxId = parseUnavailableDefaultTaxValue(selectedTaxId);
            const nextTaxId = selectedTaxId === ""
                ? null
                : unavailableTaxId ?? Number(selectedTaxId);
            if (nextTaxId !== null && !Number.isInteger(nextTaxId)) {
                setDefaultError("La taxe sélectionnée est invalide.");
                return;
            }
            if (nextTaxId !== null && unavailableTaxId === null && !taxes.some(tax => tax.id === nextTaxId)) {
                setDefaultError("La taxe sélectionnée est invalide.");
                return;
            }
            const result = await updateDefaultServiceTax(nextTaxId);
            if (result.taxId !== nextTaxId) {
                throw new Error("La réponse du serveur ne correspond pas à la taxe par défaut demandée.");
            }
            if (result.taxId !== null && !taxes.some(tax => tax.id === result.taxId)) {
                setSelectedTaxId(toUnavailableDefaultTaxValue(result.taxId));
                setDefaultWarning(`Taxe par défaut indisponible (ID ${result.taxId}) : valeur héritée conservée. Choisissez une taxe existante ou “Aucune taxe par défaut” pour la remplacer.`);
            } else {
                setSelectedTaxId(result.taxId === null ? "" : String(result.taxId));
            }
            setNotice("Taxe par défaut mise à jour.");
        } catch (error) {
            setDefaultError(error instanceof Error ? error.message : "Impossible de mettre à jour la taxe par défaut.");
        } finally {
            setSavingDefault(false);
        }
    };

    const handleCreateTax = async (event: FormEvent<HTMLFormElement>) => {
        event.preventDefault();
        const rateValue = Number(newTaxRate);
        if (!newTaxRate.trim() || Number.isNaN(rateValue)) {
            setCreateError("Le taux de taxe est obligatoire.");
            return;
        }
        if (rateValue < 0) {
            setCreateError("Le taux de taxe doit être positif.");
            return;
        }

        setSavingTax(true);
        setCreateError("");
        setNotice("");
        try {
            const created = await createServiceTax({
                name: newTaxName.trim() || null,
                rate: rateValue,
            });
            setTaxes(current => current.some(tax => tax.id === created.id) ? current : [...current, created]);
            setNewTaxName("");
            setNewTaxRate("");
            setNotice("Nouvelle taxe créée.");
        } catch (error) {
            setCreateError(error instanceof Error ? error.message : "Impossible de créer la taxe.");
        } finally {
            setSavingTax(false);
        }
    };

    return (
        <section className="mx-auto max-w-3xl space-y-6 p-6" aria-labelledby="settings-title">
            <div className="flex items-center justify-between gap-3">
                <div>
                    <h1 id="settings-title" className="text-3xl font-bold text-purple-900 dark:text-purple-100">Paramètres</h1>
                    <p className="mt-1 text-sm text-purple-700 dark:text-purple-200">Gérez uniquement votre taxe par défaut pour les nouveaux services.</p>
                </div>
                <button type="button" className={secondaryButtonClass} onClick={() => navigate("/dashboard")}>Retour au tableau de bord</button>
            </div>

            {notice && <p className="text-sm text-green-700 dark:text-green-300" role="status">{notice}</p>}

            {loading ? (
                <p className="text-purple-700 dark:text-purple-200" role="status">Chargement des paramètres...</p>
            ) : loadError ? (
                <div className={panelClass}>
                    <p className="mb-3 text-red-700 dark:text-red-300" role="alert">{loadError}</p>
                    <button type="button" className={secondaryButtonClass} onClick={() => void loadSettings()}>Réessayer</button>
                </div>
            ) : (
                <>
                    <section className={panelClass} aria-labelledby="default-tax-title">
                        <h2 id="default-tax-title" className="text-xl font-semibold">Taxe par défaut</h2>
                        <p className="mt-2 text-sm text-purple-700 dark:text-purple-200">Cette valeur est pré-sélectionnée uniquement lors de la création d&apos;un nouveau service.</p>
                        <form className="mt-4 space-y-4" onSubmit={event => void handleSaveDefault(event)} noValidate>
                            <label className="block text-sm font-semibold" htmlFor="default-tax-select">Sélectionner la taxe par défaut</label>
                            <select
                                id="default-tax-select"
                                className={fieldClass}
                                value={selectedTaxId}
                                onChange={event => setSelectedTaxId(event.target.value)}
                            >
                                <option value="">Aucune taxe par défaut</option>
                                {parseUnavailableDefaultTaxValue(selectedTaxId) !== null && (
                                    <option value={selectedTaxId}>
                                        Taxe indisponible (ID {parseUnavailableDefaultTaxValue(selectedTaxId)})
                                    </option>
                                )}
                                {taxes.map(tax => (
                                    <option key={tax.id} value={tax.id}>{formatTaxLabel(tax)}</option>
                                ))}
                            </select>
                            {defaultWarning && <p className="text-sm text-amber-700 dark:text-amber-300" role="alert">{defaultWarning}</p>}
                            {defaultError && <p className="text-sm text-red-700 dark:text-red-300" role="alert">{defaultError}</p>}
                            <button type="submit" className={buttonClass} disabled={savingDefault}>
                                {savingDefault ? "Enregistrement..." : "Enregistrer la taxe par défaut"}
                            </button>
                        </form>
                    </section>

                    <section className={panelClass} aria-labelledby="create-tax-title">
                        <h2 id="create-tax-title" className="text-xl font-semibold">Créer une taxe</h2>
                        <form className="mt-4 space-y-4" onSubmit={event => void handleCreateTax(event)} noValidate>
                            <div>
                                <label className="block text-sm font-semibold" htmlFor="new-tax-name">Nom (optionnel)</label>
                                <input
                                    id="new-tax-name"
                                    className={`${fieldClass} mt-1`}
                                    value={newTaxName}
                                    onChange={event => setNewTaxName(event.target.value)}
                                    maxLength={255}
                                />
                            </div>
                            <div>
                                <label className="block text-sm font-semibold" htmlFor="new-tax-rate">Taux (%)</label>
                                <input
                                    id="new-tax-rate"
                                    className={`${fieldClass} mt-1`}
                                    type="number"
                                    value={newTaxRate}
                                    onChange={event => setNewTaxRate(event.target.value)}
                                    min="0"
                                    step="0.01"
                                    required
                                />
                            </div>
                            {createError && <p className="text-sm text-red-700 dark:text-red-300" role="alert">{createError}</p>}
                            <button type="submit" className={buttonClass} disabled={savingTax}>{savingTax ? "Création..." : "Créer la taxe"}</button>
                        </form>
                    </section>
                </>
            )}
        </section>
    );
};

export default Settings;
