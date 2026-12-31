package ui.components;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

import com.vaadin.flow.dom.Element;

/**
 * Shared styles and helpers of the admin charts: growth animation of the bars
 * and fade-in of the chart container.
 */
final class ChartStyles {

    private static final Locale ITALY = Locale.ITALY;

    private ChartStyles() {
    }

    static void install(Element root) {
        Element style = new Element("style");
        style.setText("""
                @keyframes hostaly-bar-grow {
                    from { transform: scaleY(0); }
                    to { transform: scaleY(1); }
                }
                @keyframes hostaly-fade-in {
                    from { opacity: 0; transform: translateY(6px); }
                    to { opacity: 1; transform: translateY(0); }
                }
                .hostaly-chart {
                    animation: hostaly-fade-in 400ms ease-out both;
                }
                .hostaly-chart-bar {
                    transform-origin: bottom;
                    transition: filter 150ms ease;
                }
                .hostaly-chart-bar:hover {
                    filter: brightness(1.12);
                }
                """);
        root.appendChild(style);
    }

    static String axisText(BigDecimal value, String suffix) {
        BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        String formatted = NumberFormat.getIntegerInstance(ITALY).format(safe);
        return formatted + (suffix == null ? "" : suffix);
    }

    /** Rounds the maximum up to a multiple of the tick count for clean axis labels. */
    static BigDecimal niceMax(BigDecimal raw, int ticks) {
        if (raw == null || raw.signum() <= 0) {
            return BigDecimal.valueOf(ticks);
        }
        return raw.divide(BigDecimal.valueOf(ticks), 0, RoundingMode.CEILING)
                .multiply(BigDecimal.valueOf(ticks));
    }
}
