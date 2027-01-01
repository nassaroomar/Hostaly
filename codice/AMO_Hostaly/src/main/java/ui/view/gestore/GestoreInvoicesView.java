package ui.view.gestore;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.FlexComponent.Alignment;
import com.vaadin.flow.component.orderedlayout.FlexLayout;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;

import enums.Ruolo;
import enums.StatoFatura;
import model.Fattura;
import model.RigaFattura;
import service.AuthService;
import service.InvoiceService;
import service.Sessione;
import ui.components.PageHeader;
import ui.components.StatCard;
import ui.components.StatusBadge;
import ui.layout.MainLayout;
import ui.security.ProtectedView;
import ui.security.UiSession;
import ui.util.UiFeedback;
import ui.util.UiFormat;

/**
 * Invoices and payments desk (FR-23 .. FR-25): every invoice issued at
 * check-out with its lines, plus the registration of the payment.
 */
@Route(value = "gestore/fatture", layout = MainLayout.class)
@PageTitle("Hostaly | Fatture e incassi")
public class GestoreInvoicesView extends ProtectedView {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final InvoiceService invoices;

    private final Grid<Fattura> grid = new Grid<>(Fattura.class, false);
    private final TextField search = new TextField("Cerca");
    private final ComboBox<StatoFatura> stateFilter = new ComboBox<>("Filtra per stato");
    private final Span counter = new Span();
    private final FlexLayout stats = new FlexLayout();

    public GestoreInvoicesView(AuthService auth, InvoiceService invoices) {
        super(auth);
        this.invoices = invoices;

        add(new PageHeader("Reception", "Fatture e incassi",
                "Fatture emesse al check-out, dettaglio delle righe e registrazione del pagamento."));

        stats.getStyle().set("gap", "1rem").set("width", "100%");
        stats.setFlexWrap(FlexLayout.FlexWrap.WRAP);
        add(stats);

        search.setPlaceholder("Numero fattura, cliente o camera");
        search.setClearButtonVisible(true);
        search.addValueChangeListener(event -> refresh());

        stateFilter.setItems(StatoFatura.values());
        stateFilter.setItemLabelGenerator(GestoreInvoicesView::stateLabel);
        stateFilter.setPlaceholder("Tutti gli stati");
        stateFilter.setClearButtonVisible(true);
        stateFilter.addValueChangeListener(event -> refresh());

        counter.getStyle()
                .set("margin-left", "auto")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        HorizontalLayout toolbar = new HorizontalLayout(search, stateFilter, counter);
        toolbar.setWidthFull();
        toolbar.setWrap(true);
        toolbar.setAlignItems(Alignment.BASELINE);
        toolbar.getStyle().set("gap", "0.75rem");

        configureGrid();
        add(toolbar, grid);
    }

    @Override
    protected Ruolo requiredRole() {
        return Ruolo.GESTORE;
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        super.onAttach(attachEvent);
        refresh();
    }

    private void configureGrid() {
        grid.addColumn(GestoreInvoicesView::number).setHeader("Fattura").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(invoice -> invoice.getDataEmissione() == null ? "-"
                : invoice.getDataEmissione().format(DATE_TIME)).setHeader("Emessa il").setAutoWidth(true);
        grid.addColumn(Fattura::getNomeCliente).setHeader("Cliente").setAutoWidth(true);
        grid.addColumn(Fattura::getNumeroCamera).setHeader("Camera").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(invoice -> UiFormat.date(invoice.getCheckIn()))
                .setHeader("Check-in").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(invoice -> UiFormat.date(invoice.getCheckOut()))
                .setHeader("Check-out").setAutoWidth(true).setFlexGrow(0);
        grid.addColumn(invoice -> UiFormat.money(invoice.getTotale())).setHeader("Totale").setAutoWidth(true);
        grid.addComponentColumn(this::stateBadge).setHeader("Stato").setAutoWidth(true);
        grid.addComponentColumn(this::invoiceActions).setHeader("Azioni").setAutoWidth(true);
        grid.setAllRowsVisible(true);
    }

    private StatusBadge stateBadge(Fattura invoice) {
        return invoice.getStato() == StatoFatura.PAID
                ? new StatusBadge("Pagata", "success")
                : new StatusBadge("Da pagare", "contrast");
    }

    private HorizontalLayout invoiceActions(Fattura invoice) {
        HorizontalLayout actions = new HorizontalLayout();
        actions.setPadding(false);
        actions.setSpacing(false);
        actions.getStyle().set("gap", "0.25rem");

        Button detail = new Button("Dettaglio", event -> openDetail(invoice));
        detail.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
        actions.add(detail);

        if (invoice.getStato() == StatoFatura.ISSUED) {
            Button pay = new Button("Incassa", event -> confirmPayment(invoice));
            pay.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL,
                    ButtonVariant.LUMO_SUCCESS);
            actions.add(pay);
        }
        return actions;
    }

    private void confirmPayment(Fattura invoice) {
        UiFeedback.confirm("Registra pagamento",
                "Registrare il pagamento della fattura " + number(invoice) + " di "
                        + UiFormat.money(invoice.getTotale()) + "?",
                "Registra pagamento", false, () -> {
                    try {
                        invoices.recordPayment(UiSession.requireCurrent(), invoice.getId());
                        UiFeedback.success("Pagamento registrato per la fattura "
                                + number(invoice) + ".");
                        refresh();
                    } catch (RuntimeException ex) {
                        UiFeedback.handle(ex);
                    }
                });
    }

    private void openDetail(Fattura invoice) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Fattura " + number(invoice));
        dialog.setWidth("min(46rem, 96vw)");

        Paragraph head = new Paragraph("Cliente: " + invoice.getNomeCliente()
                + " - camera " + invoice.getNumeroCamera()
                + " - soggiorno " + UiFormat.date(invoice.getCheckIn())
                + " / " + UiFormat.date(invoice.getCheckOut()));
        head.getStyle()
                .set("margin", "0")
                .set("font-size", "var(--lumo-font-size-s)")
                .set("color", "var(--lumo-secondary-text-color)");

        Grid<RigaFattura> lines = new Grid<>(RigaFattura.class, false);
        lines.addColumn(RigaFattura::getDescrizione).setHeader("Descrizione").setAutoWidth(true);
        lines.addColumn(RigaFattura::getQuantita).setHeader("Qta").setAutoWidth(true).setFlexGrow(0);
        lines.addColumn(line -> UiFormat.money(line.getPrezzoUnitario()))
                .setHeader("Prezzo unitario").setAutoWidth(true);
        lines.addColumn(line -> UiFormat.money(line.getSubtotale())).setHeader("Subtotale").setAutoWidth(true);
        lines.setItems(invoice.getRighe());
        lines.setAllRowsVisible(true);

        H3 summaryTitle = new H3("Riepilogo");
        summaryTitle.getStyle().set("margin", "0.5rem 0 0").set("font-size", "var(--lumo-font-size-m)");

        VerticalLayout summary = new VerticalLayout(
                row("Soggiorno", invoice.getImportoCamera()),
                row("Servizi extra", invoice.getImportoServizi()),
                row("Penale", invoice.getPenale()),
                row("Sconto", invoice.getSconto()),
                row("Totale", invoice.getTotale()));
        summary.setPadding(false);
        summary.setSpacing(false);
        summary.getStyle().set("gap", "0.25rem");

        VerticalLayout content = new VerticalLayout(head, lines, summaryTitle, summary);

        if (invoice.getRighe().isEmpty()) {
            Paragraph note = new Paragraph("Le righe analitiche non sono ancora salvate dal database: "
                    + "il totale resta quello emesso al check-out.");
            note.getStyle()
                    .set("margin", "0")
                    .set("font-size", "var(--lumo-font-size-s)")
                    .set("color", "var(--lumo-secondary-text-color)");
            content.add(note);
        }
        content.setPadding(false);
        content.setSpacing(true);
        content.setWidthFull();
        dialog.add(content);

        Button close = new Button("Chiudi", event -> dialog.close());
        dialog.getFooter().add(close);
        dialog.open();
    }

    private HorizontalLayout row(String label, BigDecimal amount) {
        Span name = new Span(label);
        name.getStyle().set("min-width", "9rem");

        Span value = new Span(amount == null ? "-" : UiFormat.money(amount));
        value.getStyle().set("font-weight", "600");

        HorizontalLayout line = new HorizontalLayout(name, value);
        line.setPadding(false);
        line.setSpacing(false);
        line.getStyle().set("gap", "0.5rem");
        return line;
    }

    /** The data model has no invoice number yet: the id is used as reference. */
    private static String number(Fattura invoice) {
        return invoice.getNumeroFattura() == null || invoice.getNumeroFattura().isBlank()
                ? "#" + invoice.getId()
                : invoice.getNumeroFattura();
    }

    private static String stateLabel(StatoFatura stato) {
        return stato == StatoFatura.PAID ? "Pagata" : "Da pagare";
    }

    private void refresh() {
        try {
            List<Fattura> all = invoices.findAll();
            StatoFatura filter = stateFilter.getValue();
            String term = search.getValue() == null ? "" : search.getValue().trim().toLowerCase(Locale.ITALY);

            List<Fattura> filtered = all.stream()
                    .filter(invoice -> filter == null || invoice.getStato() == filter)
                    .filter(invoice -> term.isEmpty() || matches(invoice, term))
                    .toList();

            grid.setItems(filtered);
            counter.setText(filtered.size() + (filtered.size() == 1 ? " fattura" : " fatture"));

            BigDecimal paid = all.stream()
                    .filter(invoice -> invoice.getStato() == StatoFatura.PAID)
                    .map(Fattura::getTotale)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal open = all.stream()
                    .filter(invoice -> invoice.getStato() == StatoFatura.ISSUED)
                    .map(Fattura::getTotale)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            stats.removeAll();
            stats.add(new StatCard("Incassato", UiFormat.money(paid),
                    "Fatture pagate", VaadinIcon.MONEY));
            stats.add(new StatCard("Da incassare", UiFormat.money(open),
                    "Fatture emesse e non pagate", VaadinIcon.INVOICE));
            stats.add(new StatCard("Fatture", String.valueOf(all.size()),
                    "Totale documenti emessi", VaadinIcon.FILE_TEXT));
        } catch (RuntimeException ex) {
            UiFeedback.handle(ex);
        }
    }

    private boolean matches(Fattura invoice, String term) {
        String haystack = String.join(" ",
                number(invoice),
                invoice.getNomeCliente() == null ? "" : invoice.getNomeCliente(),
                invoice.getNumeroCamera() == null ? "" : invoice.getNumeroCamera()).toLowerCase(Locale.ITALY);
        return haystack.contains(term);
    }
}
