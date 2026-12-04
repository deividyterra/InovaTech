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

    //construtor vazio exigido pelo JPA.
    public PratoIngredienteId(){}

    //cria a chave a partir do id do prato e do ingrediente.
    public PratoIngredienteId(Integer idPrato, Integer idIngrediente){
        this.idPrato = idPrato;
        this.idIngrediente = idIngrediente;
    }

    //retorna o id do prato da chave.
    public Integer getIdPrato() {
        return idPrato;
    }

    //retorna o id do ingrediente da chave.
    public Integer getIdIngrediente() {
        return idIngrediente;
    }

    //compara duas chaves pelo id do prato e do ingrediente.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof PratoIngredienteId outro)) return false;
        return Objects.equals(idPrato, outro.idPrato) && Objects.equals(idIngrediente, outro.idIngrediente);
    }

    //gera o hash da chave a partir dos dois ids.
    @Override
    public int hashCode() {
        return Objects.hash(idPrato, idIngrediente);
    }
}
