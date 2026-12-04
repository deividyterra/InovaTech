package br.ufla.inovatech.model;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "item_pedido")
public class ItemPedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_item")
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "id_pedido")
    private Pedido pedido;
    @ManyToOne
    @JoinColumn(name = "id_prato")
    private Prato prato;
    private Integer quantidade;
    @Column(name = "valor_pedido")
    private BigDecimal valorPedido;
    private String observacao;
    @ManyToOne
    @JoinColumn(name = "id_chef")
    private Usuario chef;
    private String status;

    //retorna o id do item do pedido.
    public Integer getId() {
        return id;
    }

    //retorna o pedido ao qual o item pertence.
    public Pedido getPedido() {
        return pedido;
    }

    //altera o pedido ao qual o item pertence.
    public void setPedido(Pedido pedido) {
        this.pedido = pedido;
    }

    //retorna o prato pedido.
    public Prato getPrato() {
        return prato;
    }

    //altera o prato pedido.
    public void setPrato(Prato prato) {
        this.prato = prato;
    }

    //retorna a quantidade do prato.
    public Integer getQuantidade() {
        return quantidade;
    }

    //altera a quantidade do prato.
    public void setQuantidade(Integer quantidade) {
        this.quantidade = quantidade;
    }

    //retorna o valor do item, gravado com o preço vigente no registro do pedido.
    public BigDecimal getValorPedido() {
        return valorPedido;
    }

    //altera o valor do item.
    public void setValorPedido(BigDecimal valorPedido) {
        this.valorPedido = valorPedido;
    }

    //retorna a observação do cliente para o item.
    public String getObservacao() {
        return observacao;
    }

    //altera a observação do cliente para o item.
    public void setObservacao(String observacao) {
        this.observacao = observacao;
    }

    //retorna o chef de cozinha responsável pelo item.
    public Usuario getChef() {
        return chef;
    }

    //altera o chef de cozinha responsável pelo item.
    public void setChef(Usuario chef) {
        this.chef = chef;
    }

    //retorna o status do item.
    public String getStatus() {
        return status;
    }

    //altera o status do item.
    public void setStatus(String status) {
        this.status = status;
    }
}
