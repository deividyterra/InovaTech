package br.ufla.inovatech.service.entity;

import br.ufla.inovatech.testeCaixaPreta.EntidadeTestes;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;

public class Ingrediente extends EntidadeTestes {
    private String nome;
    private String unidadeMedida;
    private BigDecimal quantidadeEstoque;

    //cria o ingrediente de teste a partir de um payload json.
    public Ingrediente(File data) {
        super();
        try {
            new ObjectMapper().readerForUpdating(this).readValue(data);
        } catch (IOException e) {
            throw new UncheckedIOException("Erro ao ler " + data.getName(), e);
        }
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
}
