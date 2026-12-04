package br.ufla.inovatech.repository;

import br.ufla.inovatech.model.Prato;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PratoRepository extends JpaRepository<Prato, Integer> {

    Prato findByIdAndAtivoTrue(Integer id);

    List<Prato> findByAtivoTrueOrderByNomeAsc();

    @Query(value = "SELECT EXISTS (SELECT 1 FROM item_pedido WHERE id_prato = :id)", nativeQuery = true)
    boolean possuiPedidos(@Param("id") Integer id);
}
