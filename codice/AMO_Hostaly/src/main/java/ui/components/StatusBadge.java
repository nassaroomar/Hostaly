package ui.components;

import com.vaadin.flow.component.html.Span;

/**
 * Small Lumo badge used to show states, roles and activation flags in the
 * tables of the admin area.
 */
public class StatusBadge extends Span {

    public StatusBadge(String text, String theme) {
        super(text == null || text.isBlank() ? "-" : text);
        getElement().getThemeList().add("badge");
        if (theme != null && !theme.isBlank()) {
            getElement().getThemeList().add(theme);
        }
    }
}
