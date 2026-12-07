package br.ufla.inovatech.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.ufla.inovatech.model.SolicitacaoExclusao;

public interface SolicitacaoExclusaoRepository extends JpaRepository<SolicitacaoExclusao, Integer> {

    List<SolicitacaoExclusao> findByStatusOrderByCriadaEmAsc(String status);

    boolean existsByPedidoIdAndStatus(Integer idPedido, String status);
}