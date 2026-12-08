package model;

import java.math.BigDecimal;

import enums.CategoriaServizio;

/**
 * Extra service offered by the hotel. Generated from the class diagram
 * and completed with the fields that existed in the previous Service model.
 */
public class ServizioExtra {

    /**
     * Default constructor
     */
    public ServizioExtra() {
    }

    /**
     * @param nome
     * @param categoria
     * @param prezzo
     * @param descrizione
     */
    public ServizioExtra(String nome, CategoriaServizio categoria, BigDecimal prezzo, String descrizione) {
        this.nome = nome;
        this.categoria = categoria;
        this.prezzo = prezzo;
        this.descrizione = descrizione;
        this.attivo = true;
    }

    private Long id;

    private String nome;

    private CategoriaServizio categoria;

    private BigDecimal prezzo;

    private boolean attivo;

    private String descrizione;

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

    public CategoriaServizio getCategoria() {
        return categoria;
    }

    public void setCategoria(CategoriaServizio categoria) {
        this.categoria = categoria;
    }

    public BigDecimal getPrezzo() {
        return prezzo;
    }

    public void setPrezzo(BigDecimal prezzo) {
        this.prezzo = prezzo;
    }

    public boolean isAttivo() {
        return attivo;
    }

    public void setAttivo(boolean attivo) {
        this.attivo = attivo;
    }

    public String getDescrizione() {
        return descrizione;
    }

    public void setDescrizione(String descrizione) {
        this.descrizione = descrizione;
    }

    @Override
    public String toString() {
        return nome + " (" + categoria + ")";
    }
}
