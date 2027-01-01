package ui.util;

import enums.CategoriaServizio;
import enums.Ruolo;
import enums.StatoCamera;
import enums.StatoPrenotazione;
import enums.TipologiaCamera;

/**
 * User-facing Italian labels (SRS UI-02), kept in one place so every view
 * uses the same wording.
 */
public final class UiText {

    public static final String APP_NAME = "Hostaly";
    public static final String APP_SUBTITLE = "Gestione alberghiera";

    private UiText() {
    }

    public static String roleLabel(Ruolo role) {
        if (role == null) {
            return "Ospite";
        }
        return switch (role) {
            case ADMIN -> "Amministratore";
            case GESTORE -> "Gestore / Reception";
            case CLIENTE -> "Cliente";
        };
    }

    public static String areaLabel(Ruolo role) {
        if (role == null) {
            return "Area riservata";
        }
        return switch (role) {
            case ADMIN -> "Area amministrazione";
            case GESTORE -> "Area reception";
            case CLIENTE -> "Area cliente";
        };
    }

    public static String greeting(String fullName) {
        String name = fullName == null || fullName.isBlank() ? "ospite" : fullName.trim();
        return "Benvenuto, " + name;
    }

    public static String roomStatusLabel(StatoCamera stato) {
        if (stato == null) {
            return "-";
        }
        return switch (stato) {
            case AVAILABLE -> "Disponibile";
            case OCCUPIED -> "Occupata";
            case TO_CLEAN -> "Da pulire";
            case MAINTENANCE -> "Manutenzione";
        };
    }

    public static String roomTypeLabel(TipologiaCamera tipologia) {
        if (tipologia == null) {
            return "-";
        }
        return switch (tipologia) {
            case SINGLE -> "Singola";
            case DOUBLE -> "Doppia";
            case SUITE -> "Suite";
            case FAMILY -> "Famiglia";
        };
    }

    public static String serviceCategoryLabel(CategoriaServizio categoria) {
        if (categoria == null) {
            return "-";
        }
        return switch (categoria) {
            case BREAKFAST -> "Colazione";
            case RESTAURANT -> "Ristorante";
            case LAUNDRY -> "Lavanderia";
            case MINIBAR -> "Minibar";
            case SPA -> "Spa / Wellness";
            case PARKING -> "Parcheggio";
        };
    }

    public static String bookingStatusLabel(StatoPrenotazione stato) {
        if (stato == null) {
            return "-";
        }
        return switch (stato) {
            case PENDING -> "In attesa";
            case CONFIRMED -> "Confermata";
            case CHECKED_IN -> "In corso";
            case CHECKED_OUT -> "Terminata";
            case CANCELLED -> "Annullata";
            case REJECTED -> "Rifiutata";
        };
    }

    public static String monthLabel(int month) {
        return switch (month) {
            case 1 -> "Gennaio";
            case 2 -> "Febbraio";
            case 3 -> "Marzo";
            case 4 -> "Aprile";
            case 5 -> "Maggio";
            case 6 -> "Giugno";
            case 7 -> "Luglio";
            case 8 -> "Agosto";
            case 9 -> "Settembre";
            case 10 -> "Ottobre";
            case 11 -> "Novembre";
            case 12 -> "Dicembre";
            default -> String.valueOf(month);
        };
    }

    public static String monthShortLabel(int month) {
        return switch (month) {
            case 1 -> "Gen";
            case 2 -> "Feb";
            case 3 -> "Mar";
            case 4 -> "Apr";
            case 5 -> "Mag";
            case 6 -> "Giu";
            case 7 -> "Lug";
            case 8 -> "Ago";
            case 9 -> "Set";
            case 10 -> "Ott";
            case 11 -> "Nov";
            case 12 -> "Dic";
            default -> String.valueOf(month);
        };
    }
}
