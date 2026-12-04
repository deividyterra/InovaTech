package br.ufla.inovatech.model;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pagamento")
public class Pagamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pagamento")
    private Integer id;
    @OneToOne
    @JoinColumn(name = "id_pedido")
    private Pedido pedido;
    @ManyToOne
    @JoinColumn(name = "id_caixa")
    private Usuario caixa;
    private BigDecimal valor;
    @Column(name = "pago_em")
    private LocalDateTime pagoEm;

    //retorna o id do pagamento.
    public Integer getId() {
        return id;
    }

    //retorna o pedido pago.
    public Pedido getPedido() {
        return pedido;
    }

    //altera o pedido pago.
    public void setPedido(Pedido pedido) {
        this.pedido = pedido;
    }

    //retorna o caixa que registrou o pagamento.
    public Usuario getCaixa() {
        return caixa;
    }

    //altera o caixa que registrou o pagamento.
    public void setCaixa(Usuario caixa) {
        this.caixa = caixa;
    }

    //retorna o valor total pago.
    public BigDecimal getValor() {
        return valor;
    }

    //altera o valor total pago.
    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    //retorna a data e a hora do pagamento.
    public LocalDateTime getPagoEm() {
        return pagoEm;
    }

    //altera a data e a hora do pagamento.
    public void setPagoEm(LocalDateTime pagoEm) {
        this.pagoEm = pagoEm;
    }
}
