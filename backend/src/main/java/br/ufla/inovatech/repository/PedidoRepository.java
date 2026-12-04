package br.ufla.inovatech.repository;

import br.ufla.inovatech.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {

    //lista os pedidos fora do status informado, dos mais antigos para os mais novos.
    List<Pedido> findByStatusNotOrderByCriadoEmAsc(String status);

    //lista os pedidos no status informado, na ordem em que foram entregues.
    List<Pedido> findByStatusOrderByEntregueEmAsc(String status);

    //lista os pedidos no status informado registrados antes do limite.
    List<Pedido> findByStatusAndCriadoEmBefore(String status, LocalDateTime limite);
}
