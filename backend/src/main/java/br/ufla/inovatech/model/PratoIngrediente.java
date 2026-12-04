package br.ufla.inovatech.model;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "prato_ingrediente")
public class PratoIngrediente {

    @EmbeddedId
    private PratoIngredienteId id = new PratoIngredienteId();
    @ManyToOne
    @MapsId("idPrato")
    @JoinColumn(name = "id_prato")
    private Prato prato;
    @ManyToOne
    @MapsId("idIngrediente")
    @JoinColumn(name = "id_ingrediente")
    private Ingrediente ingrediente;
    private BigDecimal quantidade;

    public PratoIngrediente(){}

    public PratoIngrediente(Prato prato, Ingrediente ingrediente){
        this.prato = prato;
        this.ingrediente = ingrediente;
    }

    public PratoIngredienteId getId() {
        return id;
    }

    public Prato getPrato() {
        return prato;
    }

    public Ingrediente getIngrediente() {
        return ingrediente;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(BigDecimal quantidade) {
        this.quantidade = quantidade;
    }
}
