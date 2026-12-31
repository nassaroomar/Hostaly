package ui.components;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

/**
 * Navigable card of the administration home page: opens the configuration
 * view of a module when clicked.
 */
public class FeatureCard extends VerticalLayout {

    public FeatureCard(String title, String description, VaadinIcon icon,
                        Class<? extends Component> target) {
        setPadding(true);
        setSpacing(false);
        getStyle()
                .set("gap", "0.4rem")
                .set("min-width", "14rem")
                .set("flex", "1 1 14rem")
                .set("background", "var(--lumo-base-color)")
                .set("border", "1px solid var(--lumo-contrast-10pct)")
                .set("border-radius", "var(--lumo-border-radius-l)")
                .set("box-shadow", "var(--lumo-box-shadow-xs)")
                .set("cursor", "pointer");

        Icon badge = (icon == null ? VaadinIcon.LIST : icon).create();
        badge.setSize("20px");
        badge.getStyle().set("color", "var(--lumo-primary-color)");

        Span open = new Span("Apri");
        open.getElement().getThemeList().add("badge");
        open.getElement().getThemeList().add("primary");
        open.getStyle().set("margin-left", "auto");

        HorizontalLayout heading = new HorizontalLayout(badge, open);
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
        getElement().setAttribute("role", "link");
        getElement().setAttribute("tabindex", "0");
        addClickListener(event -> {
            if (target != null && UI.getCurrent() != null) {
                UI.getCurrent().navigate(target);
            }
        });
    }
}
