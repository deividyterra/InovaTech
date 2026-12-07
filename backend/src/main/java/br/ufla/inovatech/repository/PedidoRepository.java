package br.ufla.inovatech.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.ufla.inovatech.model.Pedido;
import jakarta.persistence.LockModeType;

public interface PedidoRepository extends JpaRepository<Pedido, Integer> {

    //lista os pedidos fora do status informado, dos mais antigos para os mais novos.
    List<Pedido> findByStatusNotOrderByCriadoEmAsc(String status);

    //lista todos os pedidos, dos mais antigos para os mais novos.
    List<Pedido> findAllByOrderByCriadoEmAsc();

    //conta os pedidos ativos vinculados ao gestor informado.
    long countByGestorResponsavel_IdAndStatusNot(Integer idGestor, String status);

    //lista os pedidos no status informado, na ordem em que foram entregues.
    List<Pedido> findByStatusOrderByEntregueEmAsc(String status);

    //lista os pedidos no status informado registrados antes do limite.
    List<Pedido> findByStatusAndCriadoEmBefore(String status, LocalDateTime limite);

    //lista os pedidos no status informado registrados a partir do início e antes do fim.
    @Query("SELECT p FROM Pedido p WHERE p.status = :status AND p.criadoEm >= :inicio AND p.criadoEm < :fim ORDER BY p.criadoEm")
    List<Pedido> buscarPorStatusNoPeriodo(@Param("status") String status, @Param("inicio") LocalDateTime inicio,
                                          @Param("fim") LocalDateTime fim);

    //busca o pedido e o bloqueia até o fim da transação, para que duas alterações não o modifiquem ao mesmo tempo.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Pedido p WHERE p.id = :id")
    Optional<Pedido> bloquear(@Param("id") Integer id);
}
