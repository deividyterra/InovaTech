package br.ufla.inovatech.service.cases;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import br.ufla.inovatech.service.entity.Usuario;
import br.ufla.inovatech.testeCaixaPreta.BaseTeste;
import br.ufla.inovatech.testeCaixaPreta.DbUtils;
import io.restassured.RestAssured;
import static io.restassured.RestAssured.given;
import io.restassured.config.HeaderConfig;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

public class UsuarioAPICasoTeste extends BaseTeste{

    private static final Logger LOGGER = Logger.getLogger(UsuarioAPICasoTeste.class.getName());
    private static final String caminho = "/usuario";

    //remove do banco usuários com o mesmo cpf, login ou e-mail antes do teste.
    public void limpar(Usuario usuario){
        cleanBefore(usuario,"cpf",usuario.getCpf());
        cleanBefore(usuario,"login_usuario",usuario.getNomeUsuario());
        cleanBefore(usuario,"email", usuario.getEmail());
    }

    //busca no banco o id do usuário pelo cpf.
    private Integer buscarId(Usuario usuario){
        Object id = DbUtils.buscarValor("SELECT " + usuario.colunaId() + " FROM public." + usuario.tabela()
                + " WHERE cpf = ?", usuario.getCpf());
        assertNotNull(id, "Usuário cadastrado não encontrado no banco");
        usuario.setId(((Number) id).intValue());
        return usuario.getId();
    }

    //envia a troca de senha usando o token informado.
    private Response alterarSenha(Integer id, String token, String senhaAtual, String novaSenha, String confirmarSenha){
        Map<String, String> corpo = new HashMap<>();
        corpo.put("senhaAtual", senhaAtual);
        corpo.put("novaSenha", novaSenha);
        corpo.put("confirmarSenha", confirmarSenha);

        RequestSpecification requisicao = given().config(RestAssured.config()
                .headerConfig(HeaderConfig.headerConfig().overwriteHeadersWithName("Authorization")));
        if (token != null) {
            requisicao.header("Authorization", "Bearer " + token);
        }
        return requisicao.contentType("application/json").body(corpo)
                .when().put(caminho + "/" + id + "/senha")
                .then().extract().response();
    }

    //consulta o perfil do usuário dono do token informado.
    private Response consultarPerfil(String token){
        RequestSpecification requisicao = given().config(RestAssured.config()
                .headerConfig(HeaderConfig.headerConfig().overwriteHeadersWithName("Authorization")));
        if (token != null) {
            requisicao.header("Authorization", "Bearer " + token);
        }
        return requisicao.when().get(caminho + "/perfil")
                .then().extract().response();
    }

    //testa a troca de senha obrigatória no primeiro acesso.
    @Test
    public void primeiroAcessoTrocaSenha(){
        Response response;
        Usuario usuario;
        String senhaOriginal;
        String token;

        LOGGER.info("Cria as entidades necessárias para o teste");
        usuario = new Usuario(getPayload("cadastro.json"));
        limpar(usuario);
        senhaOriginal = usuario.getSenha();
        response = fillFormAndGet(usuario, caminho + "/cadastro");
        assertEquals(200, response.statusCode(), "Não foi possível criar a entidade necessária para o teste");
        token = response.jsonPath().getString("token");
        buscarId(usuario);

        LOGGER.info("Efetua o login de um usuário comum e valida que a troca de senha não é exigida");
        response = fillFormAndGet(usuario, caminho + "/login");
        assertEquals(200, response.statusCode(), "Não foi possível efetuar o login com a entidade criada");
        assertFalse(response.jsonPath().getBoolean("trocarSenha"), "Troca de senha exigida para um usuário comum");

        LOGGER.info("Marca o usuário para trocar a senha e valida que o login exige a troca");
        DbUtils.executar("UPDATE public." + usuario.tabela() + " SET trocar_senha = TRUE WHERE "
                + usuario.colunaId() + " = ?", usuario.getId());
        response = fillFormAndGet(usuario, caminho + "/login");
        assertEquals(200, response.statusCode(), "Não foi possível efetuar o login com a entidade criada");
        assertTrue(response.jsonPath().getBoolean("trocarSenha"), "O login não exigiu a troca de senha");

        LOGGER.info("Consulta o próprio perfil e valida o id retornado");
        response = consultarPerfil(token);
        assertEquals(200, response.statusCode(), "Não foi possível consultar o próprio perfil");
        assertEquals(usuario.getId(), response.jsonPath().getInt("id"), "O perfil retornado não é o do usuário logado");

        LOGGER.info("Troca a senha e valida que o login não exige mais a troca");
        response = alterarSenha(usuario.getId(), token, senhaOriginal, "NovaSenha@1", "NovaSenha@1");
        assertEquals(204, response.statusCode(), "Não foi possível alterar a própria senha");
        usuario.setSenha("NovaSenha@1");
        response = fillFormAndGet(usuario, caminho + "/login");
        assertEquals(200, response.statusCode(), "Não foi possível efetuar login com a nova senha");
        assertFalse(response.jsonPath().getBoolean("trocarSenha"), "A troca de senha continua sendo exigida após a alteração");
    }

    //testa a consulta do perfil sem token.
    @Test
    public void consultarPerfilSemToken(){
        Response response;

        LOGGER.info("Tenta consultar o perfil sem token e aguarda o erro");
        response = consultarPerfil("");
        assertEquals(401, response.statusCode(), "Perfil consultado sem autenticação");
    }

    //testa que o administrador precisa da senha atual para trocar a própria senha.
    @Test
    public void administradorAlterarPropriaSenhaExigeSenhaAtual(){
        Response response;
        Integer idAdministrador;

        LOGGER.info("Consulta o perfil do administrador logado");
        response = consultarPerfil(null);
        assertEquals(200, response.statusCode(), "Não foi possível consultar o perfil do administrador");
        idAdministrador = response.jsonPath().getInt("id");

        LOGGER.info("Tenta alterar a própria senha sem informar a senha atual");
        response = alterarSenha(idAdministrador, null, null, "NovaSenha@1", "NovaSenha@1");
        assertEquals(400, response.statusCode(), "Administrador alterou a própria senha sem informar a senha atual");

        LOGGER.info("Tenta alterar a própria senha informando a senha atual incorreta");
        response = alterarSenha(idAdministrador, null, "Errada@123", "NovaSenha@1", "NovaSenha@1");
        assertEquals(400, response.statusCode(), "Administrador alterou a própria senha com a senha atual incorreta");
    }

    //testa o cadastro sem e-mail, senha, nome de usuário e cpf.
    @Test
    public void cadastroCamposObrigatorios(){
        Response response;
        Usuario usuario;

        LOGGER.info("Tenta efetuar o cadastro de um usuário faltando o email");
        usuario = new Usuario(getPayload("cadastro.json"));
        limpar(usuario);
        usuario.setEmail(null);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de obrigatoriedade do campo email");

        LOGGER.info("Tenta efetuar o cadastro de um usuário faltando o senha");
        usuario = new Usuario(getPayload("cadastro.json"));
        usuario.setSenha(null);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de obrigatoriedade do campo senha");

        LOGGER.info("Tenta efetuar o cadastro de um usuário faltando o nome de usuário");
        usuario = new Usuario(getPayload("cadastro.json"));
        usuario.setNomeUsuario(null);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de obrigatoriedade do campo nome de usuário");

        LOGGER.info("Tenta efetuar o cadastro de um usuário faltando o cpf");
        usuario = new Usuario(getPayload("cadastro.json"));
        usuario.setCpf(null);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de obrigatoriedade do campo cpf");
    }

    //testa o cadastro com uma senha fraca.
    @Test
    public void cadastroSenhaFraca(){
        Response response;
        Usuario usuario;

        LOGGER.info("Tenta efetuar o cadastro utilizando uma senha fraca");
        usuario = new Usuario(getPayload("cadastro.json"));
        limpar(usuario);
        usuario.setSenha("123");
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de senha fraca");
    }

    //testa o login com senha e nome de usuário incorretos.
    @Test
    public void loginCredenciaisIncorretas(){
        Response response;
        Usuario usuario;

        LOGGER.info("Cria as entidades necessárias para o teste");
        usuario = new Usuario(getPayload("cadastro.json"));
        limpar(usuario);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(200,response.statusCode(),"Não foi possível criar a entidade necessária para o teste");

        LOGGER.info("Tenta efetuar o login com a senha incorreta");
        usuario.setSenha("12345678Aa@");
        response = fillFormAndGet(usuario, caminho + "/login");
        assertEquals(401,response.statusCode(),"Erro na validação de senha incorreta");

        LOGGER.info("Tenta efetuar o login com o nome de usuário incorreto");
        usuario = new Usuario(getPayload("cadastro.json"));
        usuario.setNomeUsuario("joao123");
        response = fillFormAndGet(usuario,caminho + "/login");

    }

    //testa o cadastro de dois usuários com o mesmo cpf.
    @Test
    public void cadastroUnicidadeCpf(){
        Response response;
        Usuario usuario;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        usuario = new Usuario(getPayload("cadastro.json"));
        limpar(usuario);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(200,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        LOGGER.info("Tenta cadastrar outra entidade com o mesmo cpf e aguarda o erro");
        usuario.setEmail("Teste123@gmail.com");
        usuario.setNomeUsuario("Joãozinho1234");
        cleanBefore(usuario,"login_usuario",usuario.getNomeUsuario());
        cleanBefore(usuario,"email",usuario.getEmail());
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de duplicidade de cpf");

    }

}
