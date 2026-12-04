package br.ufla.inovatech.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "notificacao")
public class Notificacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_notificacao")
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;
    @ManyToOne
    @JoinColumn(name = "id_pedido")
    private Pedido pedido;
    private String tipo;
    private String mensagem;
    private Boolean lida = false;
    @Column(name = "criada_em")
    private LocalDateTime criadaEm;
    @Column(name = "lida_em")
    private LocalDateTime lidaEm;

    //retorna o id da notificação.
    public Integer getId() {
        return id;
    }

    //retorna o usuário que recebe a notificação.
    public Usuario getUsuario() {
        return usuario;
    }

    //altera o usuário que recebe a notificação.
    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    //retorna o pedido relacionado à notificação.
    public Pedido getPedido() {
        return pedido;
    }

    //altera o pedido relacionado à notificação.
    public void setPedido(Pedido pedido) {
        this.pedido = pedido;
    }

    //retorna o tipo da notificação.
    public String getTipo() {
        return tipo;
    }

    //altera o tipo da notificação.
    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    //retorna o texto exibido ao usuário.
    public String getMensagem() {
        return mensagem;
    }

    //altera o texto exibido ao usuário.
    public void setMensagem(String mensagem) {
        this.mensagem = mensagem;
    }

    //informa se o usuário já leu a notificação.
    public Boolean getLida() {
        return lida;
    }

    //marca a notificação como lida ou pendente.
    public void setLida(Boolean lida) {
        this.lida = lida;
    }

    //retorna a data de criação da notificação.
    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }

    //altera a data de criação da notificação.
    public void setCriadaEm(LocalDateTime criadaEm) {
        this.criadaEm = criadaEm;
    }

    //retorna a data em que a notificação foi lida.
    public LocalDateTime getLidaEm() {
        return lidaEm;
    }

    //altera a data em que a notificação foi lida.
    public void setLidaEm(LocalDateTime lidaEm) {
        this.lidaEm = lidaEm;
    }
}
