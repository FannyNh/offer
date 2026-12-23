import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import ServiceCatalog from "@/components/ServiceCatalog";
import {
    createService,
    createServiceCategory,
    deleteServiceCategory,
    getServiceCategories,
    getServices,
    updateCategory,
    updateService,
} from "@/api/serviceApi";
import type { ServiceCategory, ServiceEditView } from "@/types/offer";

vi.mock("@/api/serviceApi", () => ({
    createService: vi.fn(),
    createServiceCategory: vi.fn(),
    deleteServiceCategory: vi.fn(),
    getServiceCategories: vi.fn(),
    getServices: vi.fn(),
    updateCategory: vi.fn(),
    updateService: vi.fn(),
    updateServiceCategory: vi.fn(),
}));

const categories: ServiceCategory[] = [{ id: 2, name: "Design" }];
const services: ServiceEditView[] = [{
    serviceId: 7,
    title: "Sprint",
    description: "Atelier de conception",
    categoryId: 2,
    categoryName: "Design",
}];

beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getServiceCategories).mockResolvedValue(categories);
    vi.mocked(getServices).mockResolvedValue(services);
});

describe("ServiceCatalog", () => {
    it("lists categories and services and preselects the current service category while editing", async () => {
        const user = userEvent.setup();
        render(<ServiceCatalog />);

        expect(await screen.findByRole("heading", { name: "Sprint" })).toBeInTheDocument();
        expect(await screen.findByText("Sprint")).toBeInTheDocument();
        expect(screen.getByLabelText("Catégorie", { selector: "select" })).toHaveValue("2");

        await user.click(screen.getByRole("button", { name: "Modifier Sprint" }));
        const dialog = screen.getByRole("dialog");
        expect(within(dialog).getByLabelText("Catégorie")).toHaveValue("2");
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

    it("creates and updates services with selected categories", async () => {
        const user = userEvent.setup();
        const savedService: ServiceEditView = {
            serviceId: 8,
            title: "Design review",
            description: null,
            categoryId: 2,
            categoryName: "Design",
        };
        vi.mocked(createService).mockResolvedValue(savedService);
        vi.mocked(updateService).mockResolvedValue({ ...services[0], title: "Updated sprint" });
        render(<ServiceCatalog />);
        await screen.findByText("Sprint");

        await user.click(screen.getByRole("button", { name: "+ Créer un service" }));
        let dialog = screen.getByRole("dialog");
        await user.type(within(dialog).getByLabelText("Nom"), "Design review");
        const newDescription = within(dialog).getByLabelText("Description");
        await user.type(newDescription, "Multi-character service description");
        expect(newDescription).toHaveValue("Multi-character service description");
        await user.selectOptions(within(dialog).getByLabelText("Catégorie"), "2");
        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));
        expect(await screen.findByText("Design review")).toBeInTheDocument();
        expect(createService).toHaveBeenCalledWith({
            title: "Design review",
            description: "Multi-character service description",
            categoryId: 2,
        });

        await user.click(screen.getByRole("button", { name: "Modifier Sprint" }));
        dialog = screen.getByRole("dialog");
        expect(within(dialog).getByLabelText("Catégorie")).toHaveValue("2");
        const title = within(dialog).getByLabelText("Nom");
        await user.clear(title);
        await user.type(title, "Updated sprint");
        const updatedDescription = within(dialog).getByLabelText("Description");
        await user.clear(updatedDescription);
        await user.type(updatedDescription, "Edited description with multiple characters");
        expect(updatedDescription).toHaveValue("Edited description with multiple characters");
        await user.click(within(dialog).getByRole("button", { name: "Enregistrer" }));
        expect(await screen.findByText("Updated sprint")).toBeInTheDocument();
        expect(updateService).toHaveBeenCalledWith(7, {
            title: "Updated sprint",
            description: "Edited description with multiple characters",
            categoryId: 2,
        });
    });

    it("shows a clear error when deleting a category used by a service", async () => {
        const user = userEvent.setup();
        vi.mocked(deleteServiceCategory).mockRejectedValue(new Error("Service category is in use"));
        render(<ServiceCatalog />);
        await screen.findByRole("heading", { name: "Sprint" });
        await user.click(screen.getByRole("button", { name: "Supprimer Design" }));
        const dialog = screen.getByRole("dialog");
        await user.click(within(dialog).getByRole("button", { name: "Confirmer la suppression" }));
        expect(await within(dialog).findByRole("alert")).toHaveTextContent("Service category is in use");
    });
});
