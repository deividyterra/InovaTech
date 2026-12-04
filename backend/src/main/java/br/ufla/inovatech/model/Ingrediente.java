package br.ufla.inovatech.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ingrediente")
public class Ingrediente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_ingrediente")
    private Integer id;
    private String nome;
    @Column(name = "unidade_medida")
    private String unidadeMedida;
    @Column(name = "quantidade_estoque")
    private BigDecimal quantidadeEstoque;
    @Column(name = "atualizado_em")
    private LocalDateTime atualizadoEm;

    //retorna o id do ingrediente.
    public Integer getId() {
        return id;
    }

    //retorna o nome do ingrediente.
    public String getNome() {
        return nome;
    }

    //altera o nome do ingrediente.
    public void setNome(String nome) {
        this.nome = nome;
    }

    //retorna a unidade de medida do ingrediente.
    public String getUnidadeMedida() {
        return unidadeMedida;
    }

    //altera a unidade de medida do ingrediente.
    public void setUnidadeMedida(String unidadeMedida) {
        this.unidadeMedida = unidadeMedida;
    }

    //retorna a quantidade do ingrediente em estoque.
    public BigDecimal getQuantidadeEstoque() {
        return quantidadeEstoque;
    }

    //altera a quantidade do ingrediente em estoque.
    public void setQuantidadeEstoque(BigDecimal quantidadeEstoque) {
        this.quantidadeEstoque = quantidadeEstoque;
    }

    //retorna a data da última atualização do ingrediente.
    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }

    //altera a data da última atualização do ingrediente.
    public void setAtualizadoEm(LocalDateTime atualizadoEm) {
        this.atualizadoEm = atualizadoEm;
    }
}
