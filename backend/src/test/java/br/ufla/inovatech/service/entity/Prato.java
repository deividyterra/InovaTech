package br.ufla.inovatech.service.entity;

import br.ufla.inovatech.testeCaixaPreta.EntidadeTestes;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Prato extends EntidadeTestes {
    private String nome;
    private String descricao;
    private BigDecimal preco;
    private List<Map<String, Object>> ingredientes = new ArrayList<>();

    public Prato(File data) {
        super();
        try {
            new ObjectMapper().readerForUpdating(this).readValue(data);
        } catch (IOException e) {
            throw new UncheckedIOException("Erro ao ler " + data.getName(), e);
        }
    }

    public void adicionarIngrediente(Integer idIngrediente, double quantidade){
        Map<String, Object> ingrediente = new HashMap<>();
        ingrediente.put("idIngrediente", idIngrediente);
        ingrediente.put("quantidade", quantidade);
        ingredientes.add(ingrediente);
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public void setPreco(BigDecimal preco) {
        this.preco = preco;
    }

    public List<Map<String, Object>> getIngredientes() {
        return ingredientes;
    }

    public void setIngredientes(List<Map<String, Object>> ingredientes) {
        this.ingredientes = ingredientes;
    }
}
