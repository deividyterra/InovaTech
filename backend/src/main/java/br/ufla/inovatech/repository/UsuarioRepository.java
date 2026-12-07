package br.ufla.inovatech.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import br.ufla.inovatech.model.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {

    //busca um usuário pelo e-mail.
    Usuario findByEmail(String email);

    //busca um usuário pelo nome de usuário.
    Usuario findByNomeUsuario(String nomeUsuario);

    //verifica se já existe usuário com o e-mail.
    boolean existsByEmail(String email);

    //verifica se outro usuário já usa o e-mail.
    boolean existsByEmailAndIdNot(String email, Integer id);

    //verifica se outro usuário já usa o cpf.
    boolean existsByCpfAndIdNot(String cpf, Integer id);

    //conta quantos usuários têm o perfil informado.
    long countByPerfil(String perfil);

    //lista os usuários que têm o perfil informado.
    List<Usuario> findByPerfil(String perfil);

    //lista os usuários que têm o perfil informado, ordenados por nome.
    List<Usuario> findByPerfilOrderByNomeAsc(String perfil);

    //lista os usuários que têm o perfil informado, ordenados por id.
    List<Usuario> findByPerfilOrderByIdAsc(String perfil);
}