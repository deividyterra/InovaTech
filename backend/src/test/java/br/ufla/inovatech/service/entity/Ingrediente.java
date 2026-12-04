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

    public Ingrediente(File data) {
        super();
        try {
            new ObjectMapper().readerForUpdating(this).readValue(data);
        } catch (IOException e) {
            throw new UncheckedIOException("Erro ao ler " + data.getName(), e);
        }
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getUnidadeMedida() {
        return unidadeMedida;
    }

    public void setUnidadeMedida(String unidadeMedida) {
        this.unidadeMedida = unidadeMedida;
    }

    public BigDecimal getQuantidadeEstoque() {
        return quantidadeEstoque;
    }

    public void setQuantidadeEstoque(BigDecimal quantidadeEstoque) {
        this.quantidadeEstoque = quantidadeEstoque;
    }
}
