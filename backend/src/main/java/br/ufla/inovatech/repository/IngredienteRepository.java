package br.ufla.inovatech.repository;

import br.ufla.inovatech.model.Ingrediente;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface IngredienteRepository extends JpaRepository<Ingrediente, Integer> {

    //lista os ingredientes ordenados por nome.
    List<Ingrediente> findAllByOrderByNomeAsc();

    //verifica se o ingrediente está vinculado a algum prato.
    @Query(value = "SELECT EXISTS (SELECT 1 FROM prato_ingrediente WHERE id_ingrediente = :id)", nativeQuery = true)
    boolean possuiPratos(@Param("id") Integer id);
}
