package ui.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Italian formatting helpers for the views (currency, percentage, date).
 */
public final class UiFormat {

    private static final Locale ITALY = Locale.ITALY;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private UiFormat() {
    }

    public static String money(BigDecimal value) {
        return NumberFormat.getCurrencyInstance(ITALY).format(value == null ? BigDecimal.ZERO : value);
    }

    public static String percent(BigDecimal value) {
        BigDecimal safe = value == null ? BigDecimal.ZERO : value;
        return safe.toPlainString().replace('.', ',') + "%";
    }

    public static String date(LocalDate value) {
        return value == null ? "-" : value.format(DATE);
    }

    public static String factor(double value) {
        return String.format(ITALY, "%.2f", value) + "x";
    }
}
