package br.ufla.inovatech.repository;

import br.ufla.inovatech.model.Ingrediente;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface IngredienteRepository extends JpaRepository<Ingrediente, Integer> {

    //lista os ingredientes ordenados por nome.
    List<Ingrediente> findAllByOrderByNomeAsc();

    //verifica se o ingrediente está vinculado a algum prato.
    @Query(value = "SELECT EXISTS (SELECT 1 FROM prato_ingrediente WHERE id_ingrediente = :id)", nativeQuery = true)
    boolean possuiPratos(@Param("id") Integer id);

    //busca e bloqueia até o fim da transação os ingredientes usados nos pratos informados, sempre na mesma ordem
    //para evitar deadlock. Deve ser chamado antes de ler os ingredientes dos pratos, para que eles venham atualizados.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Ingrediente i WHERE i.id IN"
            + " (SELECT pi.ingrediente.id FROM PratoIngrediente pi WHERE pi.prato.id IN :idsPratos) ORDER BY i.id")
    List<Ingrediente> bloquearDosPratos(@Param("idsPratos") Collection<Integer> idsPratos);
}
