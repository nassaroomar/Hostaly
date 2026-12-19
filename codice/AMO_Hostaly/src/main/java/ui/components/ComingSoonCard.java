package ui.components;

import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

/**
 * Placeholder card for the sections that will be implemented in the next UI
 * increments; it keeps the navigation structure visible without exposing
 * unfinished actions.
 */
public class ComingSoonCard extends VerticalLayout {

    public ComingSoonCard(String title, String description, VaadinIcon icon) {
        setPadding(true);
        setSpacing(false);
        getStyle()
                .set("gap", "0.4rem")
                .set("min-width", "14rem")
                .set("flex", "1 1 14rem")
                .set("background", "var(--lumo-contrast-5pct)")
                .set("border", "1px dashed var(--lumo-contrast-20pct)")
                .set("border-radius", "var(--lumo-border-radius-l)");

        Icon badge = (icon == null ? VaadinIcon.LIST : icon).create();
        badge.setSize("20px");
        badge.getStyle().set("color", "var(--lumo-secondary-text-color)");

        Span status = new Span("In arrivo");
        status.getElement().getThemeList().add("badge");
        status.getStyle().set("margin-left", "auto");

        HorizontalLayout heading = new HorizontalLayout(badge, status);
        heading.setWidthFull();
        heading.setPadding(false);
        heading.setSpacing(true);
        heading.setAlignItems(Alignment.CENTER);

        H3 name = new H3(title);
        name.getStyle().set("margin", "0").set("font-size", "var(--lumo-font-size-m)");

        Paragraph text = new Paragraph(description);
        text.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        add(heading, name, text);
    }
}
