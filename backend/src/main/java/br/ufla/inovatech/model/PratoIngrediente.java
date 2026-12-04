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

    //construtor vazio exigido pelo JPA.
    public PratoIngrediente(){}

    //cria o vínculo entre um prato e um ingrediente.
    public PratoIngrediente(Prato prato, Ingrediente ingrediente){
        this.prato = prato;
        this.ingrediente = ingrediente;
    }

    //retorna a chave composta do vínculo.
    public PratoIngredienteId getId() {
        return id;
    }

    //retorna o prato do vínculo.
    public Prato getPrato() {
        return prato;
    }

    //retorna o ingrediente do vínculo.
    public Ingrediente getIngrediente() {
        return ingrediente;
    }

    //retorna a quantidade do ingrediente usada em uma unidade do prato.
    public BigDecimal getQuantidade() {
        return quantidade;
    }

    //altera a quantidade do ingrediente usada em uma unidade do prato.
    public void setQuantidade(BigDecimal quantidade) {
        this.quantidade = quantidade;
    }
}
