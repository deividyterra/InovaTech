package br.ufla.inovatech.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class PratoIngredienteId implements Serializable {

    @Column(name = "id_prato")
    private Integer idPrato;
    @Column(name = "id_ingrediente")
    private Integer idIngrediente;

    public PratoIngredienteId(){}

    public PratoIngredienteId(Integer idPrato, Integer idIngrediente){
        this.idPrato = idPrato;
        this.idIngrediente = idIngrediente;
    }

    public Integer getIdPrato() {
        return idPrato;
    }

    public Integer getIdIngrediente() {
        return idIngrediente;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PratoIngredienteId outro)) return false;
        return Objects.equals(idPrato, outro.idPrato) && Objects.equals(idIngrediente, outro.idIngrediente);
    }

    @Override
    public int hashCode() {
        return Objects.hash(idPrato, idIngrediente);
    }
}
