package br.ufla.inovatech.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

@Entity
@Table(name = "solicitacao_edicao")
public class SolicitacaoEdicao {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "solicitacao_id")
    @SequenceGenerator(name = "solicitacao_id", sequenceName = "solicitacao_id_seq", allocationSize = 1)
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

    @ManyToOne
    @JoinColumn(name = "id_item")
    private ItemPedido item;

    @ManyToOne
    @JoinColumn(name = "id_prato_novo")
    private Prato pratoNovo;

    @Column(name = "nome_comanda_nova")
    private String nomeComandaNova;

    private String status;
    @Column(name = "criada_em")
    private LocalDateTime criadaEm;
    @Column(name = "respondida_em")
    private LocalDateTime respondidaEm;

    //retorna o id da solicitação.
    public Integer getId() {
        return id;
    }

    //retorna o pedido que o garçom quer alterar.
    public Pedido getPedido() {
        return pedido;
    }

    //altera o pedido que o garçom quer alterar.
    public void setPedido(Pedido pedido) {
        this.pedido = pedido;
    }

    //retorna o garçom que pediu a alteração.
    public Usuario getGarcom() {
        return garcom;
    }

    //altera o garçom que pediu a alteração.
    public void setGarcom(Usuario garcom) {
        this.garcom = garcom;
    }

    //retorna o gestor de pedidos que respondeu a solicitação.
    public Usuario getGestor() {
        return gestor;
    }

    //altera o gestor de pedidos que respondeu a solicitação.
    public void setGestor(Usuario gestor) {
        this.gestor = gestor;
    }

    //retorna a alteração pedida pelo garçom.
    public String getDescricao() {
        return descricao;
    }

    //altera a alteração pedida pelo garçom.
    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    //retorna o item do pedido cujo prato o garçom quer trocar.
    public ItemPedido getItem() {
        return item;
    }

    //altera o item do pedido cujo prato o garçom quer trocar.
    public void setItem(ItemPedido item) {
        this.item = item;
    }

    //retorna o prato que deve substituir o prato do item.
    public Prato getPratoNovo() {
        return pratoNovo;
    }

    //altera o prato que deve substituir o prato do item.
    public void setPratoNovo(Prato pratoNovo) {
        this.pratoNovo = pratoNovo;
    }

    //retorna o novo nome do cliente pedido pelo garçom.
    public String getNomeComandaNova() {
        return nomeComandaNova;
    }

    //altera o novo nome do cliente pedido pelo garçom.
    public void setNomeComandaNova(String nomeComandaNova) {
        this.nomeComandaNova = nomeComandaNova;
    }

    //retorna a situação da solicitação.
    public String getStatus() {
        return status;
    }

    //altera a situação da solicitação.
    public void setStatus(String status) {
        this.status = status;
    }

    //retorna a data de envio da solicitação.
    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }

    //altera a data de envio da solicitação.
    public void setCriadaEm(LocalDateTime criadaEm) {
        this.criadaEm = criadaEm;
    }

    //retorna a data de resposta da solicitação.
    public LocalDateTime getRespondidaEm() {
        return respondidaEm;
    }

    //altera a data de resposta da solicitação.
    public void setRespondidaEm(LocalDateTime respondidaEm) {
        this.respondidaEm = respondidaEm;
    }
}
