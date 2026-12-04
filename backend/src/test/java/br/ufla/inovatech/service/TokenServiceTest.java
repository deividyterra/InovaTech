package br.ufla.inovatech.service;

import br.ufla.inovatech.dto.UsuarioTokenDTO;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class TokenServiceTest {

    private static final String SECRET = "chave-de-teste-com-pelo-menos-32-caracteres";
    private static final Integer ID = 42;

    private final TokenService service = new TokenService(SECRET, 60, new SessaoService(30));

    @Test
    void geraTokenERecuperaIdEPerfil() {
        String token = service.gerarToken(ID, "GARCOM");

        UsuarioTokenDTO usuario = service.extrairUsuario(token);

        assertEquals(ID, usuario.id());
        assertEquals("GARCOM", usuario.perfil());
        assertEquals("GARCOM", service.extrairPerfil(token));
    }

    @Test
    void tokenNaoExpoeCpfNemEmail() {
        String token = service.gerarToken(ID, "ADMINISTRADOR");

        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);

        assertFalse(payload.contains("cpf"));
        assertFalse(payload.contains("email"));
        assertFalse(payload.contains("@"));
    }

    @Test
    void extraiPerfilDeAdministrador() {
        String token = service.gerarToken(1, "ADMINISTRADOR");

        assertEquals("ADMINISTRADOR", service.extrairPerfil(token));
    }

    @Test
    void aceitaTokenComPrefixoBearer() {
        String token = service.gerarToken(ID, "ADMINISTRADOR");

        assertEquals("ADMINISTRADOR", service.extrairPerfil("Bearer " + token));
    }

    @Test
    void naoGeraTokenSemIdOuPerfil() {
        assertThrows(IllegalArgumentException.class, () -> service.gerarToken(null, "GARCOM"));
        assertThrows(IllegalArgumentException.class, () -> service.gerarToken(ID, null));
        assertThrows(IllegalArgumentException.class, () -> service.gerarToken(ID, " "));
    }

    @Test
    void rejeitaTokenAlterado() {
        String token = service.gerarToken(ID, "GARCOM");
        String adulterado = token.substring(0, token.length() - 2) + "xx";

        assertThrows(TokenInvalidoException.class, () -> service.extrairUsuario(adulterado));
    }

    @Test
    void rejeitaTokenAssinadoComOutraChave() {
        TokenService outro = new TokenService("outra-chave-diferente-com-mais-de-32-chars", 60, new SessaoService(30));
        String token = outro.gerarToken(ID, "ADMINISTRADOR");

        assertThrows(TokenInvalidoException.class, () -> service.extrairPerfil(token));
    }

    @Test
    void rejeitaTokenExpirado() {
        TokenService expiraNaHora = new TokenService(SECRET, -1, new SessaoService(30));
        String token = expiraNaHora.gerarToken(ID, "GARCOM");

        assertThrows(TokenInvalidoException.class, () -> expiraNaHora.extrairUsuario(token));
    }

    @Test
    void encerraSessaoInativa() {
        TokenService sessaoCurta = new TokenService(SECRET, 60, new SessaoService(-1));
        String token = sessaoCurta.gerarToken(ID, "GARCOM");

        assertFalse(sessaoCurta.tokenValido(token));
        assertThrows(TokenInvalidoException.class, () -> sessaoCurta.extrairUsuario(token));
    }

    @Test
    void renovaSessaoAPartirDoUltimoUso() {
        SessaoService sessaoService = new SessaoService(30);
        String sessao = sessaoService.iniciar();

        assertTrue(sessaoService.renovar(sessao));
        assertTrue(sessaoService.renovar(sessao));
        assertFalse(sessaoService.renovar("sessao-inexistente"));
        assertFalse(sessaoService.renovar(null));
    }

    @Test
    void rejeitaTokenAposLogout() {
        String token = service.gerarToken(ID, "GARCOM");
        assertTrue(service.tokenValido(token));

        service.encerrarSessao(token);

        assertFalse(service.tokenValido(token));
        assertThrows(TokenInvalidoException.class, () -> service.extrairUsuario(token));
    }

    @Test
    void rejeitaTokenDeSessaoDesconhecida() {
        TokenService outraInstancia = new TokenService(SECRET, 60, new SessaoService(30));
        String token = outraInstancia.gerarToken(ID, "GARCOM");

        assertFalse(service.tokenValido(token));
    }

    @Test
    void rejeitaTokenVazioOuMalFormado() {
        assertThrows(TokenInvalidoException.class, () -> service.extrairUsuario(null));
        assertThrows(TokenInvalidoException.class, () -> service.extrairUsuario("  "));
        assertThrows(TokenInvalidoException.class, () -> service.extrairUsuario("abc.def"));
        assertThrows(TokenInvalidoException.class, () -> service.extrairUsuario("a.b<script>.c"));
    }
}
