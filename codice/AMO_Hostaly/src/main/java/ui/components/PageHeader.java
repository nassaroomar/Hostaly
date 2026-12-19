package ui.components;

import com.vaadin.flow.component.html.H1;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

/**
 * Common heading of an area page: small context label, title and subtitle.
 */
public class PageHeader extends VerticalLayout {

    public PageHeader(String context, String title, String subtitle) {
        setPadding(false);
        setSpacing(false);
        getStyle().set("gap", "0.25rem").set("margin-bottom", "0.75rem");

        if (context != null && !context.isBlank()) {
            Span eyebrow = new Span(context.toUpperCase());
            eyebrow.getStyle()
                    .set("font-size", "var(--lumo-font-size-xs)")
                    .set("letter-spacing", "0.08em")
                    .set("font-weight", "600")
                    .set("color", "var(--lumo-primary-text-color)");
            add(eyebrow);
        }

        H1 heading = new H1(title);
        heading.getStyle().set("margin", "0").set("font-size", "var(--lumo-font-size-xxl)");
        add(heading);

        if (subtitle != null && !subtitle.isBlank()) {
            Paragraph description = new Paragraph(subtitle);
            description.getStyle()
                    .set("margin", "0")
                    .set("color", "var(--lumo-secondary-text-color)")
                    .set("max-width", "70ch");
            add(description);
        }
    }
}
