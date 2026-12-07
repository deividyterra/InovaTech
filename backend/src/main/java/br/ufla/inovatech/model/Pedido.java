package br.ufla.inovatech.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.DynamicUpdate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "pedido")
@DynamicUpdate
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_pedido")
    private Integer id;
    @ManyToOne
    @JoinColumn(name = "id_garcom")
    private Usuario garcom;
    @Column(name = "numero_mesa")
    private Integer numeroMesa;
    @Column(name = "nome_comanda")
    private String nomeComanda;
    private String status;
    @Column(name = "criado_em")
    private LocalDateTime criadoEm;
    @Column(name = "confirmado_em")
    private LocalDateTime confirmadoEm;
    @Column(name = "entregue_em")
    private LocalDateTime entregueEm;
    @Column(name = "encerrado_em")
    private LocalDateTime encerradoEm;
    @ManyToOne
    @JoinColumn(name = "id_ultimo_editor")
    private Usuario ultimoEditor;
    @ManyToOne
    @JoinColumn(name = "id_gestor_responsavel")
    private Usuario gestorResponsavel;
    @Column(name = "editado_em")
    private LocalDateTime editadoEm;
    @OneToMany(mappedBy = "pedido")
    @OrderBy("id")
    private List<ItemPedido> itens = new ArrayList<>();

    //retorna o id do pedido.
    public Integer getId() {
        return id;
    }

    //retorna o garçom que registrou o pedido.
    public Usuario getGarcom() {
        return garcom;
    }

    //altera o garçom que registrou o pedido.
    public void setGarcom(Usuario garcom) {
        this.garcom = garcom;
    }

    //retorna o número da mesa do pedido.
    public Integer getNumeroMesa() {
        return numeroMesa;
    }

    //altera o número da mesa do pedido.
    public void setNumeroMesa(Integer numeroMesa) {
        this.numeroMesa = numeroMesa;
    }

    //retorna o nome da comanda do pedido.
    public String getNomeComanda() {
        return nomeComanda;
    }

    //altera o nome da comanda do pedido.
    public void setNomeComanda(String nomeComanda) {
        this.nomeComanda = nomeComanda;
    }

    //retorna o status do pedido.
    public String getStatus() {
        return status;
    }

    //altera o status do pedido.
    public void setStatus(String status) {
        this.status = status;
    }

    //retorna a data de registro do pedido, início do tempo de espera.
    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    //altera a data de registro do pedido.
    public void setCriadoEm(LocalDateTime criadoEm) {
        this.criadoEm = criadoEm;
    }

    //retorna a data em que o pedido seguiu para a cozinha.
    public LocalDateTime getConfirmadoEm() {
        return confirmadoEm;
    }

    //altera a data em que o pedido seguiu para a cozinha.
    public void setConfirmadoEm(LocalDateTime confirmadoEm) {
        this.confirmadoEm = confirmadoEm;
    }

    //retorna a data de entrega do pedido ao cliente.
    public LocalDateTime getEntregueEm() {
        return entregueEm;
    }

    //altera a data de entrega do pedido ao cliente.
    public void setEntregueEm(LocalDateTime entregueEm) {
        this.entregueEm = entregueEm;
    }

    //retorna a data em que o pagamento foi registrado e o pedido encerrado.
    public LocalDateTime getEncerradoEm() {
        return encerradoEm;
    }

    //altera a data de encerramento do pedido.
    public void setEncerradoEm(LocalDateTime encerradoEm) {
        this.encerradoEm = encerradoEm;
    }

    //retorna o Gestor de Pedidos que fez a última edição do pedido.
    public Usuario getUltimoEditor() {
        return ultimoEditor;
    }

    //altera o Gestor de Pedidos que fez a última edição do pedido.
    public void setUltimoEditor(Usuario ultimoEditor) {
        this.ultimoEditor = ultimoEditor;
    }

    //retorna o gestor de pedidos responsável pelo pedido.
    public Usuario getGestorResponsavel() {
        return gestorResponsavel;
    }

    //altera o gestor de pedidos responsável pelo pedido.
    public void setGestorResponsavel(Usuario gestorResponsavel) {
        this.gestorResponsavel = gestorResponsavel;
    }

    //retorna a data da última edição do pedido.
    public LocalDateTime getEditadoEm() {
        return editadoEm;
    }

    //altera a data da última edição do pedido.
    public void setEditadoEm(LocalDateTime editadoEm) {
        this.editadoEm = editadoEm;
    }

    //retorna os itens do pedido ordenados pelo id.
    public List<ItemPedido> getItens() {
        return itens;
    }
}
