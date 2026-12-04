package br.ufla.inovatech.model;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "usuario")
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_usuario")
    private Integer id;
    private String nome;
    private String email;
    @Column(name = "login_usuario")
    private String nomeUsuario;
    private String senha;
    @Column(name = "cpf", length = 11, nullable = false, unique = true)
    @JdbcTypeCode(SqlTypes.CHAR)
    private String cpf;
    private String perfil;
    @Column(name = "trocar_senha")
    private boolean trocarSenha;

    //informa se o usuário precisa trocar a senha.
    public boolean isTrocarSenha() {
        return trocarSenha;
    }

    //define se o usuário precisa trocar a senha.
    public void setTrocarSenha(boolean trocarSenha) {
        this.trocarSenha = trocarSenha;
    }

    //retorna o perfil de acesso do usuário.
    public String getPerfil() {
        return perfil;
    }

    //altera o perfil de acesso do usuário.
    public void setPerfil(String perfil) {
        this.perfil = perfil;
    }

    //retorna o id do usuário.
    public Integer getId() {
        return id;
    }

    //retorna o cpf do usuário.
    public String getCpf() {
        return cpf;
    }

    //altera o cpf do usuário.
    public void setCpf(String cpf) {
        this.cpf = cpf;
    }

    //retorna a senha criptografada do usuário.
    public String getSenha() {
        return senha;
    }

    //altera a senha criptografada do usuário.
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

    //retorna o e-mail do usuário.
    public String getEmail() {
        return email;
    }

    //altera o e-mail do usuário.
    public void setEmail(String email) {
        this.email = email;
    }

    //retorna o nome do usuário.
    public String getNome() {
        return nome;
    }

    //altera o nome do usuário.
    public void setNome(String nome) {
        this.nome = nome;
    }
}
