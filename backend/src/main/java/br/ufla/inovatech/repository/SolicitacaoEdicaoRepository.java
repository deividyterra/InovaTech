package br.ufla.inovatech.repository;

import br.ufla.inovatech.model.SolicitacaoEdicao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SolicitacaoEdicaoRepository extends JpaRepository<SolicitacaoEdicao, Integer> {

    //lista as solicitações na situação informada, das mais antigas para as mais novas.
    List<SolicitacaoEdicao> findByStatusOrderByCriadaEmAsc(String status);

    //lista as solicitações do pedido que estão na situação e são do tipo informados.
    List<SolicitacaoEdicao> findByPedidoIdAndTipoAndStatus(Integer idPedido, String tipo, String status);

    //informa se o pedido ainda tem alguma solicitação na situação informada.
    boolean existsByPedidoIdAndStatus(Integer idPedido, String status);
}
