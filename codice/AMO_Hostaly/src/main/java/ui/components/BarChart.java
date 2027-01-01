package ui.components;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;

/**
 * Vertical bar chart with X/Y axes, grid lines and animated bars. The Y axis
 * automatically spans from zero to the largest value of the series.
 */
public class BarChart extends VerticalLayout {

    /** A single bar: X label, numeric value and already formatted value. */
    public record Bar(String label, BigDecimal value, String valueLabel) {
    }

    private static final int TICKS = 4;
    private static final String PLOT_HEIGHT = "14rem";
    private static final String Y_AXIS_WIDTH = "4.5rem";

    public BarChart(List<Bar> bars) {
        this(bars, "€");
    }

    public BarChart(List<Bar> bars, String unitSuffix) {
        setPadding(false);
        setSpacing(false);
        setWidthFull();
        getStyle().set("gap", "0.35rem");
        getElement().getClassList().add("hostaly-chart");
        ChartStyles.install(getElement());

        if (bars == null || bars.isEmpty()) {
            Span empty = new Span("Nessun dato disponibile");
            empty.getStyle()
                    .set("font-size", "var(--lumo-font-size-s)")
                    .set("color", "var(--lumo-secondary-text-color)");
            add(empty);
            return;
        }

        BigDecimal max = ChartStyles.niceMax(bars.stream()
                .map(Bar::value)
                .filter(value -> value != null && value.signum() > 0)
                .max(BigDecimal::compareTo)
                .orElse(BigDecimal.ONE), TICKS);

        HorizontalLayout body = new HorizontalLayout();
        body.setWidthFull();
        body.setPadding(false);
        body.setSpacing(false);
        body.getStyle().set("gap", "0.35rem").set("align-items", "stretch");

        body.add(yAxis(max, unitSuffix), plot(bars, max));

        HorizontalLayout xAxis = new HorizontalLayout();
        xAxis.setPadding(false);
        xAxis.setSpacing(false);
        xAxis.getStyle()
                .set("gap", "0.4rem")
                .set("padding", "0 0.4rem")
                .set("width", "calc(100% - " + Y_AXIS_WIDTH + " - 0.35rem)")
                .set("margin-left", "calc(" + Y_AXIS_WIDTH + " + 0.35rem)")
                .set("box-sizing", "border-box");
        for (Bar bar : bars) {
            xAxis.add(xAxisLabel(bar.label()));
        }

        add(body, xAxis);
    }

    private VerticalLayout yAxis(BigDecimal max, String unitSuffix) {
        VerticalLayout yAxis = new VerticalLayout();
        yAxis.setPadding(false);
        yAxis.setSpacing(false);
        yAxis.getStyle()
                .set("width", Y_AXIS_WIDTH)
                .set("min-width", Y_AXIS_WIDTH)
                .set("height", PLOT_HEIGHT)
                .set("justify-content", "space-between")
                .set("align-items", "flex-end")
                .set("padding-right", "0.3rem")
                .set("box-sizing", "border-box")
                .set("font-size", "0.7rem")
                .set("color", "var(--lumo-secondary-text-color)");
        for (int i = TICKS; i >= 0; i--) {
            BigDecimal tick = max.multiply(BigDecimal.valueOf(i))
                    .divide(BigDecimal.valueOf(TICKS), 0, RoundingMode.HALF_UP);
            Span label = new Span(ChartStyles.axisText(tick, unitSuffix));
            label.getStyle().set("line-height", "1").set("white-space", "nowrap");
            yAxis.add(label);
        }
        return yAxis;
    }

    private Div plot(List<Bar> bars, BigDecimal max) {
        Div plot = new Div();
        plot.getStyle()
                .set("position", "relative")
                .set("flex", "1")
                .set("min-width", "0")
                .set("height", PLOT_HEIGHT)
                .set("border-left", "1px solid var(--lumo-contrast-30pct)")
                .set("border-bottom", "1px solid var(--lumo-contrast-30pct)")
                .set("box-sizing", "border-box");

        for (int i = 1; i < TICKS; i++) {
            Div line = new Div();
            line.getStyle()
                    .set("position", "absolute")
                    .set("left", "0")
                    .set("right", "0")
                    .set("bottom", (i * 100 / TICKS) + "%")
                    .set("border-top", "1px dashed var(--lumo-contrast-10pct)")
                    .set("pointer-events", "none");
            plot.add(line);
        }

        Div barsBox = new Div();
        barsBox.getStyle()
                .set("position", "absolute")
                .set("inset", "0")
                .set("display", "flex")
                .set("align-items", "flex-end")
                .set("gap", "0.4rem")
                .set("padding", "0 0.4rem")
                .set("box-sizing", "border-box");

        int index = 0;
        for (Bar bar : bars) {
            BigDecimal value = bar.value() == null ? BigDecimal.ZERO : bar.value();
            BigDecimal percentage = value.signum() <= 0
                    ? BigDecimal.ZERO
                    : value.multiply(BigDecimal.valueOf(100)).divide(max, 2, RoundingMode.HALF_UP);

            Div column = new Div();
            column.getStyle()
                    .set("flex", "1")
                    .set("min-width", "0")
                    .set("height", "100%")
                    .set("display", "flex")
                    .set("align-items", "flex-end")
                    .set("justify-content", "center");

            Div fill = new Div();
            fill.getElement().getClassList().add("hostaly-chart-bar");
            fill.getStyle()
                    .set("width", "100%")
                    .set("max-width", "3rem")
                    .set("height", percentage.toPlainString() + "%")
                    .set("min-height", value.signum() > 0 ? "2px" : "0")
                    .set("background", "var(--lumo-primary-color)")
                    .set("border-radius", "var(--lumo-border-radius-s) var(--lumo-border-radius-s) 0 0")
                    .set("animation", "hostaly-bar-grow 700ms cubic-bezier(0.22, 1, 0.36, 1) "
                            + (index * 55) + "ms both");
            String tooltip = (bar.label() == null ? "" : bar.label()) + ": "
                    + (bar.valueLabel() == null ? "" : bar.valueLabel());
            fill.getElement().setAttribute("title", tooltip);
            fill.getElement().setAttribute("aria-label", tooltip);

            column.add(fill);
            barsBox.add(column);
            index++;
        }
        plot.add(barsBox);
        return plot;
    }

    private Span xAxisLabel(String text) {
        Span label = new Span(text == null ? "-" : text);
        label.getElement().setAttribute("title", text == null ? "-" : text);
        label.getStyle()
                .set("flex", "1")
                .set("min-width", "0")
                .set("text-align", "center")
                .set("font-size", "0.7rem")
                .set("color", "var(--lumo-secondary-text-color)")
                .set("overflow", "hidden")
                .set("text-overflow", "ellipsis")
                .set("white-space", "nowrap");
        return label;
    }
}
