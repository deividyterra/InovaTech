package br.ufla.inovatech.service.entity;

import br.ufla.inovatech.testeCaixaPreta.EntidadeTestes;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;

public class Usuario extends EntidadeTestes{
    private String nome;
    private String email;
    private String senha;
    private String nomeUsuario;
    private String cpf;

    //cria o usuário de teste com nome, e-mail, nome de usuário e id.
    public Usuario(String nome,String email,String nomeUsuario,Integer id){
        super(id);
        this.email = email;
        this.nome = nome;
        this.nomeUsuario = nomeUsuario;
    };

    //cria o usuário de teste com nome, e-mail, nome de usuário e senha.
    public Usuario(String nome,String email,String nomeUsuario,String senha){
        this.email = email;
        this.nome = nome;
        this.nomeUsuario = nomeUsuario;
        this.senha = senha;
    }

    //cria uma cópia de outro usuário de teste.
    public Usuario(Usuario data){
        this.email = data.getEmail();
        this.senha = data.getSenha();
        this.nomeUsuario = data.getNomeUsuario();
        this.nome = data.getNome();
        this.cpf = getCpf();
        super.setId(data.getId());
    }

    //cria o usuário de teste a partir de um payload json.
    public Usuario(File data) {
        super();
        try {
            new ObjectMapper().readerForUpdating(this).readValue(data);
        } catch (IOException e) {
            throw new UncheckedIOException("Erro ao ler " + data.getName(), e);
        }
    }

    //retorna o cpf do usuário.
    public String getCpf() {
        return cpf;
    }

    //altera o cpf do usuário.
    public void setCpf(String cpf) {
        this.cpf = cpf;
    }

    //retorna o nome do usuário.
    public String getNome() {
        return nome;
    }

    //altera o nome do usuário.
    public void setNome(String nome) {
        this.nome = nome;
    }

    //retorna o e-mail do usuário.
    public String getEmail() {
        return email;
    }

    //altera o e-mail do usuário.
    public void setEmail(String email) {
        this.email = email;
    }

    //retorna a senha do usuário.
    public String getSenha() {
        return senha;
    }

    //altera a senha do usuário.
    public void setSenha(String senha) {
        this.senha = senha;
    }

    //retorna o nome de usuário usado no login.
    public String getNomeUsuario() {
        return nomeUsuario;
    }

    //altera o nome de usuário usado no login.
    public void setNomeUsuario(String nomeUsuario) {
        this.nomeUsuario = nomeUsuario;
    }
}
