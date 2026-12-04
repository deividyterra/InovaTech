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

    //cria o prato de teste a partir de um payload json.
    public Prato(File data) {
        super();
        try {
            new ObjectMapper().readerForUpdating(this).readValue(data);
        } catch (IOException e) {
            throw new UncheckedIOException("Erro ao ler " + data.getName(), e);
        }
    }

    //adiciona um ingrediente com a quantidade usada no prato.
    public void adicionarIngrediente(Integer idIngrediente, double quantidade){
        Map<String, Object> ingrediente = new HashMap<>();
        ingrediente.put("idIngrediente", idIngrediente);
        ingrediente.put("quantidade", quantidade);
        ingredientes.add(ingrediente);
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

    //retorna os ingredientes enviados no corpo da requisição.
    public List<Map<String, Object>> getIngredientes() {
        return ingredientes;
    }

    //substitui os ingredientes enviados no corpo da requisição.
    public void setIngredientes(List<Map<String, Object>> ingredientes) {
        this.ingredientes = ingredientes;
    }
}
