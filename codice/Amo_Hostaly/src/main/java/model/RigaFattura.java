package model;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Analytical line of an invoice, mapped on the invoice_lines table of the
 * ERD (SRS FR-24). The line kind follows the values documented in the data
 * model notes: 'ROOM' for the stay, 'SERVICE' for an extra service.
 */
public class RigaFattura {

    /** Line kind: room stay (ERD invoice_lines.kind = 'ROOM'). */
    public static final String TIPO_ROOM = "ROOM";

    /** Line kind: extra service (ERD invoice_lines.kind = 'SERVICE'). */
    public static final String TIPO_SERVICE = "SERVICE";

    /**
     * Default constructor
     */
    public RigaFattura() {
    }

    /**
     * @param tipo
     * @param descrizione
     * @param quantita
     * @param prezzoUnitario
     * @param dataRiga
     */
    public RigaFattura(String tipo, String descrizione, int quantita,
                       BigDecimal prezzoUnitario, LocalDate dataRiga) {
        this.tipo = tipo;
        this.descrizione = descrizione;
        this.quantita = quantita;
        this.prezzoUnitario = prezzoUnitario;
        this.dataRiga = dataRiga;
    }

    private Long id;

    private long idFattura;

    private String tipo;

    private String descrizione;

    private int quantita;

    private BigDecimal prezzoUnitario;

    private LocalDate dataRiga;

    /**
     * @return quantity * unit price
     */
    public BigDecimal getSubtotale() {
        if (prezzoUnitario == null) {
            return BigDecimal.ZERO;
        }
        return prezzoUnitario.multiply(BigDecimal.valueOf(quantita));
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public long getIdFattura() {
        return idFattura;
    }

    public void setIdFattura(long idFattura) {
        this.idFattura = idFattura;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public String getDescrizione() {
        return descrizione;
    }

    public void setDescrizione(String descrizione) {
        this.descrizione = descrizione;
    }

    public int getQuantita() {
        return quantita;
    }

    public void setQuantita(int quantita) {
        this.quantita = quantita;
    }

    public BigDecimal getPrezzoUnitario() {
        return prezzoUnitario;
    }

    public void setPrezzoUnitario(BigDecimal prezzoUnitario) {
        this.prezzoUnitario = prezzoUnitario;
    }

    public LocalDate getDataRiga() {
        return dataRiga;
    }

    public void setDataRiga(LocalDate dataRiga) {
        this.dataRiga = dataRiga;
    }

    @Override
    public String toString() {
        return tipo + " x" + quantita + " @" + prezzoUnitario;
    }
}
