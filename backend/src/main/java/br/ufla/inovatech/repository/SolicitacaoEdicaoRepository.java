package br.ufla.inovatech.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.ufla.inovatech.model.SolicitacaoEdicao;

public interface SolicitacaoEdicaoRepository extends JpaRepository<SolicitacaoEdicao, Integer> {

    //lista as solicitações na situação informada, das mais antigas para as mais novas.
    List<SolicitacaoEdicao> findByStatusOrderByCriadaEmAsc(String status);

    //lista as solicitações de edição do pedido que estão na situação informada.
    List<SolicitacaoEdicao> findByPedidoIdAndStatus(Integer idPedido, String status);

    //informa se o pedido ainda tem alguma solicitação na situação informada.
    boolean existsByPedidoIdAndStatus(Integer idPedido, String status);
}
