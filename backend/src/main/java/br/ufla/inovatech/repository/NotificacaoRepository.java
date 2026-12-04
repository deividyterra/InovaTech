package br.ufla.inovatech.repository;

import br.ufla.inovatech.model.Notificacao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificacaoRepository extends JpaRepository<Notificacao, Integer> {

    //lista as notificações não lidas do usuário, das mais antigas para as mais novas.
    List<Notificacao> findByUsuarioIdAndLidaFalseOrderByCriadaEmAsc(Integer idUsuario);
}
