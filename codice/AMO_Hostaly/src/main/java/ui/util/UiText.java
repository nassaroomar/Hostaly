package ui.util;

import enums.Ruolo;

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
}
