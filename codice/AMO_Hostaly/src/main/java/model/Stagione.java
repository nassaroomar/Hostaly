package model;

import java.time.LocalDate;

/**
 * Season with a price multiplier. Generated from the class diagram and
 * completed with the fields that existed in the previous Season model.
 */
public class Stagione {

    /**
     * Default constructor
     */
    public Stagione() {
    }

    /**
     * @param nome
     * @param dataInizio
     * @param dataFine
     * @param moltiplicatore
     */
    public Stagione(String nome, LocalDate dataInizio, LocalDate dataFine, double moltiplicatore) {
        this.nome = nome;
        this.dataInizio = dataInizio;
        this.dataFine = dataFine;
        this.moltiplicatore = moltiplicatore;
    }

    private Long id;

    private String nome;

    private LocalDate dataInizio;

    private LocalDate dataFine;

    private double moltiplicatore;

    /**
     * True when the given date falls inside the season window (both bounds
     * included).
     *
     * @param data
     * @return
     */
    public boolean applicabileA(LocalDate data) {
        if (data == null || dataInizio == null || dataFine == null) {
            return false;
        }
        return !data.isBefore(dataInizio) && !data.isAfter(dataFine);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public LocalDate getDataInizio() {
        return dataInizio;
    }

    public void setDataInizio(LocalDate dataInizio) {
        this.dataInizio = dataInizio;
    }

    public LocalDate getDataFine() {
        return dataFine;
    }

    public void setDataFine(LocalDate dataFine) {
        this.dataFine = dataFine;
    }

    public double getMoltiplicatore() {
        return moltiplicatore;
    }

    public void setMoltiplicatore(double moltiplicatore) {
        this.moltiplicatore = moltiplicatore;
    }

    @Override
    public String toString() {
        return nome + " (" + dataInizio + " - " + dataFine + ")";
    }
}
