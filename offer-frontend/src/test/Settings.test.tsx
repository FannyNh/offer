import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import Settings from "@/pages/Settings";
import {
    createServiceTax,
    getDefaultServiceTax,
    getServiceTaxes,
    updateDefaultServiceTax,
} from "@/api/serviceApi";

const navigateMock = vi.fn();

vi.mock("react-router-dom", async () => {
    const actual = await vi.importActual<typeof import("react-router-dom")>("react-router-dom");
    return {
        ...actual,
        useNavigate: () => navigateMock,
    };
});

vi.mock("@/api/serviceApi", () => ({
    createServiceTax: vi.fn(),
    getDefaultServiceTax: vi.fn(),
    getServiceTaxes: vi.fn(),
    updateDefaultServiceTax: vi.fn(),
}));

beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getServiceTaxes).mockResolvedValue([{ id: 10, name: "TVA", rate: 20 }]);
    vi.mocked(getDefaultServiceTax).mockResolvedValue({ taxId: 10 });
});

describe("Settings", () => {
    it("loads taxes and updates default tax", async () => {
        const user = userEvent.setup();
        vi.mocked(updateDefaultServiceTax).mockResolvedValue({ taxId: null });

        render(<Settings />);
        const select = await screen.findByLabelText("Sélectionner la taxe par défaut");
        expect(select).toHaveValue("10");

        await user.selectOptions(select, "");
        await user.click(screen.getByRole("button", { name: "Enregistrer la taxe par défaut" }));

        await waitFor(() => expect(updateDefaultServiceTax).toHaveBeenCalledWith(null));
        expect(await screen.findByRole("status")).toHaveTextContent("Taxe par défaut mise à jour.");
    });

    it("creates a tax and keeps explicit default selection", async () => {
        const user = userEvent.setup();
        vi.mocked(createServiceTax).mockResolvedValue({ id: 22, name: "TVA réduite", rate: 5.5 });

        render(<Settings />);
        await screen.findByLabelText("Sélectionner la taxe par défaut");

        await user.type(screen.getByLabelText("Nom (optionnel)"), "TVA réduite");
        await user.type(screen.getByLabelText("Taux (%)"), "5.5");
        await user.click(screen.getByRole("button", { name: "Créer la taxe" }));

        await waitFor(() => expect(createServiceTax).toHaveBeenCalledWith({ name: "TVA réduite", rate: 5.5 }));
        expect(screen.getByRole("status")).toHaveTextContent("Nouvelle taxe créée.");
        expect(screen.getByLabelText("Sélectionner la taxe par défaut")).toHaveValue("10");
    });

    it("keeps unavailable legacy default tax visible with warning", async () => {
        vi.mocked(getDefaultServiceTax).mockResolvedValue({ taxId: 999 });
        render(<Settings />);
        const select = await screen.findByLabelText("Sélectionner la taxe par défaut");
        expect(select).toHaveValue("__unavailable__:999");
        expect(await screen.findByRole("alert")).toHaveTextContent(
            "Taxe par défaut indisponible (ID 999) : valeur héritée conservée.",
        );
        expect(screen.getByRole("option", { name: "Taxe indisponible (ID 999)" })).toBeInTheDocument();
    });

    it("shows loading and handles load errors", async () => {
        vi.mocked(getServiceTaxes).mockRejectedValue(new Error("Chargement impossible"));

        render(<Settings />);
        expect(screen.getByRole("status")).toHaveTextContent("Chargement des paramètres...");
        expect(await screen.findByRole("alert")).toHaveTextContent("Chargement impossible");
    });

    it("shows API errors when saving default tax fails", async () => {
        const user = userEvent.setup();
        vi.mocked(updateDefaultServiceTax).mockRejectedValue(new Error("Erreur serveur"));

        render(<Settings />);
        await screen.findByLabelText("Sélectionner la taxe par défaut");
        await user.click(screen.getByRole("button", { name: "Enregistrer la taxe par défaut" }));

        expect(await screen.findByRole("alert")).toHaveTextContent("Erreur serveur");
    });

    it("surfaces server mismatch when saved default tax response differs", async () => {
        const user = userEvent.setup();
        vi.mocked(updateDefaultServiceTax).mockResolvedValue({ taxId: 999 });

        render(<Settings />);
        await screen.findByLabelText("Sélectionner la taxe par défaut");
        await user.click(screen.getByRole("button", { name: "Enregistrer la taxe par défaut" }));

        expect(await screen.findByRole("alert")).toHaveTextContent(
            "La réponse du serveur ne correspond pas à la taxe par défaut demandée.",
        );
    });

    it("navigates back to dashboard", async () => {
        const user = userEvent.setup();
        render(<Settings />);
        await screen.findByLabelText("Sélectionner la taxe par défaut");

        await user.click(screen.getByRole("button", { name: "Retour au tableau de bord" }));
        expect(navigateMock).toHaveBeenCalledWith("/dashboard");
    });
});
