package br.ufla.inovatech.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "historico_status")
public class HistoricoStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_historico")
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "id_pedido")
    private Pedido pedido;
    @ManyToOne
    @JoinColumn(name = "id_item")
    private ItemPedido item;
    @ManyToOne
    @JoinColumn(name = "id_usuario")
    private Usuario usuario;
    private String status;
    @Column(name = "alterado_em")
    private LocalDateTime alteradoEm;

    //retorna o id do registro de histórico.
    public Integer getId() {
        return id;
    }

    //retorna o pedido que mudou de status.
    public Pedido getPedido() {
        return pedido;
    }

    //altera o pedido que mudou de status.
    public void setPedido(Pedido pedido) {
        this.pedido = pedido;
    }

    //retorna o item que mudou de status, ou null quando a mudança é do pedido.
    public ItemPedido getItem() {
        return item;
    }

    //altera o item que mudou de status.
    public void setItem(ItemPedido item) {
        this.item = item;
    }

    //retorna o usuário que fez a mudança, ou null quando foi o próprio sistema.
    public Usuario getUsuario() {
        return usuario;
    }

    //altera o usuário que fez a mudança.
    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    //retorna o novo status registrado.
    public String getStatus() {
        return status;
    }

    //altera o novo status registrado.
    public void setStatus(String status) {
        this.status = status;
    }

    //retorna a data e hora da mudança.
    public LocalDateTime getAlteradoEm() {
        return alteradoEm;
    }

    //altera a data e hora da mudança.
    public void setAlteradoEm(LocalDateTime alteradoEm) {
        this.alteradoEm = alteradoEm;
    }
}
