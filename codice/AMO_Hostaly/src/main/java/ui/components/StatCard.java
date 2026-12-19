package ui.components;

import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

/**
 * Compact KPI card used by the role dashboards.
 */
public class StatCard extends VerticalLayout {

    public StatCard(String title, String value, String detail, VaadinIcon icon) {
        setPadding(true);
        setSpacing(false);
        getStyle()
                .set("gap", "0.35rem")
                .set("min-width", "12rem")
                .set("flex", "1 1 12rem")
                .set("background", "var(--lumo-base-color)")
                .set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("box-shadow", "var(--lumo-box-shadow-xs)");

        Icon badge = icon == null ? VaadinIcon.CHART.create() : icon.create();
        badge.setSize("18px");
        badge.getStyle().set("color", "var(--lumo-primary-color)");

        Span label = new Span(title);
        label.getStyle()
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        HorizontalLayout heading = new HorizontalLayout(badge, label);
        heading.setPadding(false);
        heading.setSpacing(true);
        heading.setAlignItems(Alignment.CENTER);

        H2 amount = new H2(value == null ? "-" : value);
        amount.getStyle().set("margin", "0").set("font-size", "var(--lumo-font-size-xxl)");

        add(heading, amount);

        if (detail != null && !detail.isBlank()) {
            Span note = new Span(detail);
            note.getStyle()
                    .set("font-size", "var(--lumo-font-size-xs)")
                    .set("color", "var(--lumo-secondary-text-color)");
            add(note);
        }
    }
}
