import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import ServiceCatalog from "@/components/ServiceCatalog";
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
    updateCategory,
    updateService,
    updateServiceTax,
} from "@/api/serviceApi";
import type { ServiceCategory, ServiceEditView, ServiceTax, ServiceUnit } from "@/types/offer";

vi.mock("@/api/serviceApi", () => ({
    createService: vi.fn(),
    createServiceCategory: vi.fn(),
    createServiceTax: vi.fn(),
    createServiceUnit: vi.fn(),
    deleteServiceCategory: vi.fn(),
    getDefaultServiceTax: vi.fn(),
    getServiceCategories: vi.fn(),
    getServiceTaxes: vi.fn(),
    getServiceUnits: vi.fn(),
    getServices: vi.fn(),
    updateCategory: vi.fn(),
    updateService: vi.fn(),
    updateServiceTax: vi.fn(),
    updateServiceCategory: vi.fn(),
}));

const categories: ServiceCategory[] = [{ id: 2, name: "Design" }];
const taxes: ServiceTax[] = [{ id: 10, name: "TVA", rate: 20 }];
const units: ServiceUnit[] = [{ id: 3, code: "J", label: "Jour" }];
const services: ServiceEditView[] = [
    {
        serviceId: 7,
        title: "Sprint",
        description: "Atelier de conception",
        categoryId: 2,
        categoryName: "Design",
        taxId: null,
        unitId: null,
    },
];

const deferred = <T,>() => {
    let resolve!: (value: T) => void;
    const promise = new Promise<T>(res => {
        resolve = res;
    });
    return { promise, resolve };
};

beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getServiceCategories).mockResolvedValue(categories);
    vi.mocked(getServices).mockResolvedValue(services);
    vi.mocked(getServiceTaxes).mockResolvedValue(taxes);
    vi.mocked(getServiceUnits).mockResolvedValue(units);
    vi.mocked(getDefaultServiceTax).mockResolvedValue({ taxId: 10 });
});

describe("ServiceCatalog", () => {
    it("lists categories and legacy services without tax", async () => {
        render(<ServiceCatalog />);

        expect(await screen.findByRole("heading", { name: "Sprint" })).toBeInTheDocument();
        expect(screen.getByText("Taxe : Non définie (service historique)")).toBeInTheDocument();
        expect(screen.getByText("Unité : Aucune")).toBeInTheDocument();
    });

    it("validates and creates a category through a modal", async () => {
        const user = userEvent.setup();
        vi.mocked(createServiceCategory).mockResolvedValue({ id: 3, name: "Strategy" });
        render(<ServiceCatalog />);
        await screen.findByRole("heading", { name: "Sprint" });
        await user.click(screen.getByRole("button", { name: "+ Créer une catégorie" }));
        const dialog = screen.getByRole("dialog");
        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));
        expect(await within(dialog).findByRole("alert")).toHaveTextContent("obligatoire");
        expect(createServiceCategory).not.toHaveBeenCalled();

        await user.type(within(dialog).getByLabelText("Nom"), "Strategy");
        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));
        expect(await screen.findByRole("button", { name: "Modifier Strategy" })).toBeInTheDocument();
        expect(createServiceCategory).toHaveBeenCalledWith("Strategy");
    });

    it("edits and deletes categories with modal interactions", async () => {
        const user = userEvent.setup();
        vi.mocked(updateCategory).mockResolvedValue({ id: 2, name: "Product design" });
        vi.mocked(deleteServiceCategory).mockResolvedValue(undefined);
        render(<ServiceCatalog />);
        await screen.findByRole("heading", { name: "Sprint" });

        await user.click(screen.getByRole("button", { name: "Modifier Design" }));
        const editDialog = screen.getByRole("dialog");
        const name = within(editDialog).getByLabelText("Nom");
        await user.clear(name);
        await user.type(name, "Product design");
        await user.click(within(editDialog).getByRole("button", { name: "Enregistrer" }));
        expect(await screen.findByRole("button", { name: "Modifier Product design" })).toBeInTheDocument();
        expect(updateCategory).toHaveBeenCalledWith(2, "Product design");

        await user.click(screen.getByRole("button", { name: "Supprimer Product design" }));
        const deleteDialog = screen.getByRole("dialog");
        await user.click(within(deleteDialog).getByRole("button", { name: "Confirmer la suppression" }));
        await waitFor(() => expect(deleteServiceCategory).toHaveBeenCalledWith(2));
        expect(screen.queryByRole("button", { name: "Modifier Product design" })).not.toBeInTheDocument();
    });

    it("preselects configured default tax and allows inline tax and unit creation", async () => {
        const user = userEvent.setup();
        vi.mocked(createServiceTax).mockResolvedValue({ id: 12, name: "TVA réduite", rate: 5.5 });
        vi.mocked(createServiceUnit).mockResolvedValue({ id: 5, code: "H", label: "Heure" });
        vi.mocked(createService).mockResolvedValue({
            serviceId: 8,
            title: "Design review",
            description: null,
            categoryId: 2,
            categoryName: "Design",
            taxId: 12,
            unitId: 5,
        });

        render(<ServiceCatalog />);
        await screen.findByText("Sprint");

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        const dialog = screen.getByRole("dialog");
        expect(within(dialog).getByLabelText("Taxe")).toHaveValue("10");

        await user.type(within(dialog).getByLabelText("Nom"), "Design review");
        await user.type(within(dialog).getByLabelText("Description"), "Multi-character service description");
        await user.selectOptions(within(dialog).getByLabelText("Catégorie"), "2");

        await user.clear(within(dialog).getByLabelText("Taux (%)"));
        await user.type(within(dialog).getByLabelText("Taux (%)"), "5.5");
        await user.type(within(dialog).getByLabelText("Nom (optionnel)"), "TVA réduite");
        await user.click(within(dialog).getByRole("button", { name: "Créer cette taxe" }));
        expect(createServiceTax).toHaveBeenCalledWith({ name: "TVA réduite", rate: 5.5 });
        expect(within(dialog).getByLabelText("Taxe")).toHaveValue("12");

        await user.type(within(dialog).getByLabelText("Code"), "H");
        await user.type(within(dialog).getByLabelText("Libellé"), "Heure");
        await user.click(within(dialog).getByRole("button", { name: "Créer cette unité" }));
        expect(createServiceUnit).toHaveBeenCalledWith({ code: "H", label: "Heure" });
        expect(within(dialog).getByLabelText("Unité (optionnel)")).toHaveValue("5");

        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));
        expect(await screen.findByText("Design review")).toBeInTheDocument();
        expect(createService).toHaveBeenCalledWith({
            title: "Design review",
            description: "Multi-character service description",
            categoryId: 2,
            taxId: 12,
            unitId: 5,
        });
    });

    it("keeps tax unselected and explains when backend default tax no longer exists", async () => {
        const user = userEvent.setup();
        vi.mocked(getDefaultServiceTax).mockResolvedValue({ taxId: 999 });
        render(<ServiceCatalog />);
        await screen.findByText("Sprint");

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        const dialog = screen.getByRole("dialog");
        expect(within(dialog).getByLabelText("Taxe")).toHaveValue("");
        expect(within(dialog).getByRole("alert")).toHaveTextContent(
            "La taxe par défaut configurée (ID 999) n'est plus disponible. Sélectionnez une taxe pour ce service.",
        );
    });

    it("preserves current dialog edits and does not reopen another form after deferred inline create resolves", async () => {
        const user = userEvent.setup();
        const taxRequest = deferred<ServiceTax>();
        vi.mocked(createServiceTax).mockReturnValue(taxRequest.promise);
        render(<ServiceCatalog />);
        await screen.findByText("Sprint");

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        const dialog = screen.getByRole("dialog");

        await user.type(within(dialog).getByLabelText("Nom"), "Draft");
        await user.type(within(dialog).getByLabelText("Taux (%)"), "5.5");
        await user.click(within(dialog).getByRole("button", { name: "Créer cette taxe" }));

        await user.type(within(dialog).getByLabelText("Nom"), " updated");
        expect(within(dialog).getByLabelText("Nom")).toHaveValue("Draft updated");
        await user.click(within(dialog).getByRole("button", { name: "Annuler" }));

        await user.click(screen.getByRole("button", { name: "+ Créer une catégorie" }));
        expect(screen.getByRole("heading", { name: "Créer une catégorie" })).toBeInTheDocument();

        taxRequest.resolve({ id: 12, name: "TVA réduite", rate: 5.5 });

        await waitFor(() => {
            expect(screen.getByRole("heading", { name: "Créer une catégorie" })).toBeInTheDocument();
        });
        expect(screen.queryByLabelText("Taxe")).not.toBeInTheDocument();
    });

    it("does not apply pending inline create tax to a reopened create dialog instance", async () => {
        const user = userEvent.setup();
        const taxRequest = deferred<ServiceTax>();
        vi.mocked(createServiceTax).mockReturnValue(taxRequest.promise);
        render(<ServiceCatalog />);
        await screen.findByText("Sprint");

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        let dialog = screen.getByRole("dialog");
        await user.type(within(dialog).getByLabelText("Taux (%)"), "5.5");
        await user.click(within(dialog).getByRole("button", { name: "Créer cette taxe" }));
        await user.click(within(dialog).getByRole("button", { name: "Annuler" }));

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        dialog = screen.getByRole("dialog");
        await user.type(within(dialog).getByLabelText("Nom"), "Nouveau service");
        expect(within(dialog).getByLabelText("Taxe")).toHaveValue("10");

        taxRequest.resolve({ id: 12, name: "TVA réduite", rate: 5.5 });

        await waitFor(() => {
            expect(within(dialog).getByLabelText("Nom")).toHaveValue("Nouveau service");
        });
        expect(within(dialog).getByLabelText("Taxe")).toHaveValue("10");
    });

    it("does not apply pending inline create tax to a reopened edit dialog instance", async () => {
        const user = userEvent.setup();
        const taxRequest = deferred<ServiceTax>();
        vi.mocked(createServiceTax).mockReturnValue(taxRequest.promise);
        render(<ServiceCatalog />);
        await screen.findByText("Sprint");

        await user.click(screen.getByRole("button", { name: "Modifier Sprint" }));
        let dialog = screen.getByRole("dialog");
        await user.type(within(dialog).getByLabelText("Taux (%)"), "5.5");
        await user.click(within(dialog).getByRole("button", { name: "Créer cette taxe" }));
        await user.click(within(dialog).getByRole("button", { name: "Annuler" }));

        await user.click(screen.getByRole("button", { name: "Modifier Sprint" }));
        dialog = screen.getByRole("dialog");
        await user.type(within(dialog).getByLabelText("Nom"), " revisité");
        await user.selectOptions(within(dialog).getByLabelText("Taxe"), "10");
        expect(within(dialog).getByLabelText("Taxe")).toHaveValue("10");

        taxRequest.resolve({ id: 12, name: "TVA réduite", rate: 5.5 });

        await waitFor(() => {
            expect(within(dialog).getByLabelText("Nom")).toHaveValue("Sprint revisité");
        });
        expect(within(dialog).getByLabelText("Taxe")).toHaveValue("10");
    });

    it("handles simultaneous deferred inline requests and avoids duplicate reused unit options", async () => {
        const user = userEvent.setup();
        const taxRequest = deferred<ServiceTax>();
        const unitRequest = deferred<ServiceUnit>();
        vi.mocked(createServiceTax).mockReturnValue(taxRequest.promise);
        vi.mocked(createServiceUnit).mockReturnValue(unitRequest.promise);
        render(<ServiceCatalog />);
        await screen.findByText("Sprint");

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        const dialog = screen.getByRole("dialog");

        expect(within(dialog).getAllByRole("option", { name: "Jour (J)" })).toHaveLength(1);

        await user.type(within(dialog).getByLabelText("Nom"), "Service concurrent");
        await user.type(within(dialog).getByLabelText("Nom (optionnel)"), "TVA réduite");
        await user.type(within(dialog).getByLabelText("Taux (%)"), "5.5");
        await user.type(within(dialog).getByLabelText("Code"), "J");
        await user.type(within(dialog).getByLabelText("Libellé"), "Jour");
        await user.click(within(dialog).getByRole("button", { name: "Créer cette taxe" }));
        await user.click(within(dialog).getByRole("button", { name: "Créer cette unité" }));

        unitRequest.resolve({ id: 3, code: "J", label: "Jour" });
        await waitFor(() => expect(within(dialog).getByLabelText("Unité (optionnel)")).toHaveValue("3"));
        await user.type(within(dialog).getByLabelText("Nom"), " édité");
        expect(within(dialog).getByLabelText("Nom")).toHaveValue("Service concurrent édité");

        taxRequest.resolve({ id: 12, name: "TVA réduite", rate: 5.5 });
        await waitFor(() => expect(within(dialog).getByLabelText("Taxe")).toHaveValue("12"));
        expect(within(dialog).getByLabelText("Nom")).toHaveValue("Service concurrent édité");
        expect(within(dialog).getAllByRole("option", { name: "Jour (J)" })).toHaveLength(1);
    });

    it("requires selecting a tax when creating or editing a service", async () => {
        const user = userEvent.setup();
        vi.mocked(getDefaultServiceTax).mockResolvedValue({ taxId: null });
        vi.mocked(updateService).mockResolvedValue({
            ...services[0],
            taxId: 10,
            unitId: 3,
            title: "Updated sprint",
            description: "Edited description",
        });
        render(<ServiceCatalog />);
        await screen.findByText("Sprint");

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        let dialog = screen.getByRole("dialog");
        await user.type(within(dialog).getByLabelText("Nom"), "Without tax");
        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));
        expect(await within(dialog).findByRole("alert")).toHaveTextContent("taxe est obligatoire");
        expect(createService).not.toHaveBeenCalled();

        await user.click(within(dialog).getByRole("button", { name: "Annuler" }));
        await user.click(screen.getByRole("button", { name: "Modifier Sprint" }));
        dialog = screen.getByRole("dialog");
        expect(within(dialog).getByLabelText("Taxe")).toHaveValue("");
        await user.type(within(dialog).getByLabelText("Nom"), " modifié");
        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));
        expect(await within(dialog).findByRole("alert")).toHaveTextContent("taxe est obligatoire");

        await user.selectOptions(within(dialog).getByLabelText("Taxe"), "10");
        await user.selectOptions(within(dialog).getByLabelText("Unité (optionnel)"), "3");
        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));
        expect(updateService).toHaveBeenCalledWith(7, {
            title: "Sprint modifié",
            description: "Atelier de conception",
            categoryId: 2,
            taxId: 10,
            unitId: 3,
        });
    });

    it("shows clear errors when inline creation fails", async () => {
        const user = userEvent.setup();
        vi.mocked(createServiceTax).mockRejectedValue(new Error("Tax error"));
        vi.mocked(createServiceUnit).mockRejectedValue(new Error("Unit error"));

        render(<ServiceCatalog />);
        await screen.findByRole("heading", { name: "Sprint" });
        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        const dialog = screen.getByRole("dialog");

        await user.type(within(dialog).getByLabelText("Taux (%)"), "20");
        await user.click(within(dialog).getByRole("button", { name: "Créer cette taxe" }));
        expect(await within(dialog).findByRole("alert")).toHaveTextContent("Tax error");

        await user.type(within(dialog).getByLabelText("Code"), "H");
        await user.type(within(dialog).getByLabelText("Libellé"), "Heure");
        await user.click(within(dialog).getByRole("button", { name: "Créer cette unité" }));
        expect(await within(dialog).findByRole("alert")).toHaveTextContent("Unit error");
    });

    it("edits a shared tax from dashboard catalog, keeps ids selected and updates labels", async () => {
        const user = userEvent.setup();
        vi.mocked(getServices).mockResolvedValue([{
            serviceId: 7,
            title: "Sprint",
            description: "Atelier de conception",
            categoryId: 2,
            categoryName: "Design",
            taxId: 10,
            unitId: null,
        }]);
        vi.mocked(updateServiceTax).mockResolvedValue({ id: 10, name: "TVA standard", rate: 21 });
        render(<ServiceCatalog />);
        await screen.findByRole("heading", { name: "Sprint" });

        expect(screen.getByText(/Une taxe est partagée : toute modification impacte tous les services qui l'utilisent\./)).toBeInTheDocument();

        await user.click(screen.getByRole("button", { name: "Modifier taxe TVA (20 %)" }));
        const editDialog = screen.getByRole("dialog");
        await user.clear(within(editDialog).getByLabelText("Nom (optionnel)"));
        await user.type(within(editDialog).getByLabelText("Nom (optionnel)"), "TVA standard");
        await user.clear(within(editDialog).getByLabelText("Taux (%)"));
        await user.type(within(editDialog).getByLabelText("Taux (%)"), "21");
        await user.click(within(editDialog).getByRole("button", { name: "Enregistrer" }));

        await waitFor(() => expect(updateServiceTax).toHaveBeenCalledWith(10, { name: "TVA standard", rate: 21 }));
        expect(screen.getByRole("status")).toHaveTextContent("Taxe modifiée. La mise à jour s'applique à tous les services qui utilisent cette taxe.");
        expect(screen.getByText("Taxe : TVA standard (21 %)")).toBeInTheDocument();

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        const createDialog = screen.getByRole("dialog");
        expect(within(createDialog).getByLabelText("Taxe")).toHaveValue("10");
        expect(within(createDialog).getByRole("option", { name: "TVA standard (21 %)" })).toBeInTheDocument();
    });

    it("shows tax edit error when shared update fails", async () => {
        const user = userEvent.setup();
        vi.mocked(updateServiceTax).mockRejectedValue(new Error("Erreur de mise à jour"));
        render(<ServiceCatalog />);
        await screen.findByRole("heading", { name: "Sprint" });

        await user.click(screen.getByRole("button", { name: "Modifier taxe TVA (20 %)" }));
        const dialog = screen.getByRole("dialog");
        await user.clear(within(dialog).getByLabelText("Taux (%)"));
        await user.type(within(dialog).getByLabelText("Taux (%)"), "21");
        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));

        expect(await within(dialog).findByRole("alert")).toHaveTextContent("Erreur de mise à jour");
    });
});
