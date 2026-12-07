package br.ufla.inovatech.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "solicitacao_exclusao")
public class SolicitacaoExclusao {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "solicitacao_id")
    @jakarta.persistence.SequenceGenerator(name = "solicitacao_id", sequenceName = "solicitacao_id_seq", allocationSize = 1)
    @Column(name = "id_solicitacao")
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "id_pedido")
    private Pedido pedido;
    @ManyToOne
    @JoinColumn(name = "id_garcom")
    private Usuario garcom;
    @ManyToOne
    @JoinColumn(name = "id_gestor")
    private Usuario gestor;
    private String descricao;
    private String status;
    @Column(name = "criada_em")
    private LocalDateTime criadaEm;
    @Column(name = "respondida_em")
    private LocalDateTime respondidaEm;

    public Integer getId() {
        return id;
    }

    public Pedido getPedido() {
        return pedido;
    }

    public void setPedido(Pedido pedido) {
        this.pedido = pedido;
    }

    public Usuario getGarcom() {
        return garcom;
    }

    public void setGarcom(Usuario garcom) {
        this.garcom = garcom;
    }

    public Usuario getGestor() {
        return gestor;
    }

    public void setGestor(Usuario gestor) {
        this.gestor = gestor;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }

    public void setCriadaEm(LocalDateTime criadaEm) {
        this.criadaEm = criadaEm;
    }

    public LocalDateTime getRespondidaEm() {
        return respondidaEm;
    }

    public void setRespondidaEm(LocalDateTime respondidaEm) {
        this.respondidaEm = respondidaEm;
    }
}