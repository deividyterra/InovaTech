package br.ufla.inovatech.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "prato")
public class Prato {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_prato")
    private Integer id;
    private String nome;
    private String descricao;
    private BigDecimal preco;
    private Boolean ativo = true;
    @OneToMany(mappedBy = "prato", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<PratoIngrediente> ingredientes = new ArrayList<>();

    //retorna o id do prato.
    public Integer getId() {
        return id;
    }

    //retorna o nome do prato.
    public String getNome() {
        return nome;
    }

    //altera o nome do prato.
    public void setNome(String nome) {
        this.nome = nome;
    }

    //retorna a descrição do prato.
    public String getDescricao() {
        return descricao;
    }

    //altera a descrição do prato.
    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    //retorna o preço do prato.
    public BigDecimal getPreco() {
        return preco;
    }

    //altera o preço do prato.
    public void setPreco(BigDecimal preco) {
        this.preco = preco;
    }

    //informa se o prato está ativo no cardápio.
    public Boolean getAtivo() {
        return ativo;
    }

    //ativa ou desativa o prato no cardápio.
    public void setAtivo(Boolean ativo) {
        this.ativo = ativo;
    }

    //retorna os ingredientes vinculados ao prato.
    public List<PratoIngrediente> getIngredientes() {
        return ingredientes;
    }
}
