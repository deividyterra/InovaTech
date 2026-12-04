package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.UsuarioTokenDTO;
import br.ufla.inovatech.dto.usuario.AlterarSenhaRequest;
import br.ufla.inovatech.dto.usuario.AtualizaRequest;
import br.ufla.inovatech.dto.usuario.LoginRequest;
import br.ufla.inovatech.dto.usuario.LerResponse;
import br.ufla.inovatech.dto.usuario.CadastroRequest;
import br.ufla.inovatech.dto.usuario.TokenResponse;
import br.ufla.inovatech.model.Usuario;
import br.ufla.inovatech.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.ArrayList;
import java.util.List;

@Service
public class UsuarioService {

    private PasswordEncoder passwordEncoder;
    private UsuarioRepository usuarioRepository;
    private TokenService tokenService;

    //recebe o repositório, o codificador de senha e o serviço de token.
    public UsuarioService(UsuarioRepository usuarioRepository,PasswordEncoder passwordEncoder,TokenService tokenService){
        this.passwordEncoder = passwordEncoder;
        this.usuarioRepository = usuarioRepository;
        this.tokenService = tokenService;
    }

    //cria o usuário com a senha criptografada e retorna o token dele.
public String cadastrar(@RequestBody CadastroRequest request){

        Usuario usuario = new Usuario();
        usuario.setEmail(request.email());
        usuario.setNome(request.nome());
        usuario.setNomeUsuario(request.nomeUsuario());
        usuario.setSenha(passwordEncoder.encode(request.senha()));
        usuario.setCpf(request.cpf());
        usuario.setPerfil(request.perfil());
        usuario.setTrocarSenha(false);
        usuarioRepository.save(usuario);

        return tokenService.gerarToken(usuario.getId(), usuario.getPerfil());
    }

    //valida o login e a senha e retorna o token, avisando se precisa trocar a senha.
    public TokenResponse autenticar(@RequestBody LoginRequest request){
        Usuario usuario = usuarioRepository.findByNomeUsuario(request.nomeUsuario());
        if (usuario == null || !passwordEncoder.matches(request.senha(), usuario.getSenha())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuário ou senha inválidos");
        }
        String token = tokenService.gerarToken(usuario.getId(), usuario.getPerfil());
        return new TokenResponse(token, "Login realizado com sucesso", usuario.isTrocarSenha());
    }

    //retorna os dados do usuário dono do token.
    public LerResponse consultarLogado(UsuarioTokenDTO solicitante){
        Usuario usuario = consultarId(solicitante.id());
        return usuario != null ? paraResponse(usuario) : null;
    }

    //busca um usuário pelo id, retornando null se não existir.
    public Usuario consultarId(Integer id){
        return usuarioRepository.findById(id).orElse(null);
    }

    //consulta um usuário pelo id sem expor a senha, retornando null se não existir.
    public LerResponse consultarPorId(Integer id){
        Usuario usuario = consultarId(id);
        return usuario != null ? paraResponse(usuario) : null;
    }

    //converte o usuário para a resposta da consulta, sem a senha.
    private LerResponse paraResponse(Usuario u){
        return new LerResponse(u.getId(), u.getEmail(), u.getNome(), u.getNomeUsuario(), u.getCpf(), u.getPerfil());
    }

    //exclui o usuário, impedindo a exclusão do último administrador.
    public boolean deletar(Integer id){
        Usuario usuario = consultarId(id);
        if (usuario == null) return false;

        // RN13: o sistema deve ter sempre pelo menos um Administrador cadastrado.
        if ("ADMINISTRADOR".equals(usuario.getPerfil())
                && usuarioRepository.countByPerfil("ADMINISTRADOR") <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Não é possível excluir o último Administrador do sistema");
        }

        usuarioRepository.delete(usuario);
        return true;
    }

    //altera nome, e-mail e cpf, impedindo repetir os de outro usuário.
    public LerResponse atualizar(Integer id, AtualizaRequest request){
        Usuario usuario = consultarId(id);
        if (usuario == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado");
        }
        if (usuarioRepository.existsByCpfAndIdNot(request.cpf(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "CPF já vinculado a outro usuário");
        }
        if (usuarioRepository.existsByEmailAndIdNot(request.email(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail já vinculado a outro usuário");
        }

        usuario.setNome(request.nome());
        usuario.setEmail(request.email());
        usuario.setCpf(request.cpf());
        usuarioRepository.save(usuario);

        return paraResponse(usuario);
    }

    //troca a senha validando a senha atual e a confirmação.
    public void alterarSenha(Integer id, AlterarSenhaRequest request, UsuarioTokenDTO solicitante){
        Usuario usuario = consultarId(id);
        if (usuario == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuário não encontrado");
        }

        boolean ehAdministrador = "ADMINISTRADOR".equals(solicitante.perfil());
        boolean ehProprioUsuario = usuario.getId().equals(solicitante.id());
        if (!ehAdministrador && !ehProprioUsuario) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Você só pode alterar a sua própria senha");
        }
        if (ehProprioUsuario
                && (request.senhaAtual() == null || !passwordEncoder.matches(request.senhaAtual(), usuario.getSenha()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha atual incorreta");
        }

        if (!request.novaSenha().equals(request.confirmarSenha())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A confirmação é diferente da nova senha");
        }

        usuario.setSenha(passwordEncoder.encode(request.novaSenha()));
        if (ehProprioUsuario) {
            usuario.setTrocarSenha(false);
        }
        usuarioRepository.save(usuario);
    }

    //verifica se o token é válido e pertence a um administrador.
    public HttpStatus validarPermissao(String token){
        if (!tokenService.tokenValido(token)) return HttpStatus.UNAUTHORIZED;
        if (!"ADMINISTRADOR".equals(tokenService.extrairPerfil(token))) return HttpStatus.FORBIDDEN;
        return HttpStatus.OK;
    }

    //retorna todos os usuários cadastrados.
    public List<LerResponse> consultarTodos(){
        List<Usuario> usuarios = usuarioRepository.findAll();
        List<LerResponse> responses = new ArrayList<>();
        for(Usuario u : usuarios){
            responses.add(paraResponse(u));
        }
        return responses;
    }

}
