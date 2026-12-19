package ui.util;

import java.io.Serializable;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;

import service.AuthException;

/**
 * Uniform notifications, confirm dialogs and error translation for the UI
 * (SRS UI-04 / UI-05): business errors are shown as readable messages,
 * technical errors are logged and replaced by a generic Italian message.
 */
public final class UiFeedback {

    private static final Logger LOGGER = LogManager.getLogger(UiFeedback.class);
    private static final int DURATION = 4000;

    private UiFeedback() {
    }

    public static void success(String message) {
        show(message, NotificationVariant.LUMO_SUCCESS);
    }

    public static void warning(String message) {
        show(message, NotificationVariant.LUMO_WARNING);
    }

    public static void error(String message) {
        show(message, NotificationVariant.LUMO_ERROR);
    }

    public static void info(String message) {
        show(message, NotificationVariant.LUMO_PRIMARY);
    }

    /**
     * Shows a safe message for the exception and never exposes stack traces
     * or internal details to the user (SRS UI-05).
     */
    public static void handle(Throwable error) {
        if (error instanceof AuthException businessError) {
            error(businessError.getMessage());
            return;
        }
        LOGGER.error("event=UI_ACTION_FAILED", error);
        error("Si e' verificato un errore imprevisto. Riprova tra poco.");
    }

    /**
     * Opens a confirmation dialog before a critical operation (SRS UI-04).
     */
    public static void confirm(String header, String message, String confirmLabel,
                               boolean destructive, UiAction action) {
        UI ui = UI.getCurrent();
        if (ui == null) {
            error("Impossibile aprire la finestra di conferma. Riprova.");
            return;
        }
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(header);
        dialog.setText(message);
        dialog.setCancelable(true);
        dialog.setCancelText("Annulla");
        dialog.setConfirmText(confirmLabel);
        dialog.setConfirmButtonTheme(destructive ? "error primary" : "primary");
        dialog.addConfirmListener(event -> {
            try {
                action.run();
            } catch (RuntimeException ex) {
                handle(ex);
            }
        });
        dialog.addClosedListener(event -> dialog.getElement().removeFromParent());
        ui.add(dialog);
        dialog.open();
    }

    private static void show(String message, NotificationVariant variant) {
        Notification notification = new Notification(message, DURATION, Notification.Position.TOP_CENTER);
        notification.addThemeVariants(variant);
        notification.open();
    }

    /** Serializable callback used by confirmation dialogs. */
    @FunctionalInterface
    public interface UiAction extends Serializable {
        void run();
    }
}
