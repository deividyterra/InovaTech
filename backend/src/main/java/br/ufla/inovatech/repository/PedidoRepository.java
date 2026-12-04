package br.ufla.inovatech.repository;

import br.ufla.inovatech.model.Pedido;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {

    //lista os pedidos fora do status informado, dos mais antigos para os mais novos.
    List<Pedido> findByStatusNotOrderByCriadoEmAsc(String status);

    //lista os pedidos no status informado, na ordem em que foram entregues.
    List<Pedido> findByStatusOrderByEntregueEmAsc(String status);

    //lista os pedidos no status informado registrados antes do limite.
    List<Pedido> findByStatusAndCriadoEmBefore(String status, LocalDateTime limite);

    //lista os pedidos no status informado registrados a partir do início e antes do fim.
    @Query("SELECT p FROM Pedido p WHERE p.status = :status AND p.criadoEm >= :inicio AND p.criadoEm < :fim ORDER BY p.criadoEm")
    List<Pedido> buscarPorStatusNoPeriodo(@Param("status") String status, @Param("inicio") LocalDateTime inicio,
                                          @Param("fim") LocalDateTime fim);
}
