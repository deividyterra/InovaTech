package br.ufla.inovatech.service.cases;

import br.ufla.inovatech.service.entity.Usuario;
import br.ufla.inovatech.testeCaixaPreta.BaseTeste;
import br.ufla.inovatech.testeCaixaPreta.DbUtils;
import io.restassured.RestAssured;
import io.restassured.config.HeaderConfig;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.logging.Logger;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class UsuarioAPICasoTeste extends BaseTeste{

    private static final Logger LOGGER = Logger.getLogger(UsuarioAPICasoTeste.class.getName());
    private static final String caminho = "/usuario";

    //remove do banco usuários com o mesmo cpf, login ou e-mail antes do teste.
    public void limpar(Usuario usuario){
        cleanBefore(usuario,"cpf",usuario.getCpf());
        cleanBefore(usuario,"login_usuario",usuario.getNomeUsuario());
        cleanBefore(usuario,"email", usuario.getEmail());
    }

    //testa o cadastro, login, edição e exclusão de um usuário.
    @Test
    public void usuarioFluxoSimples(){
        Response response;
        Usuario usuario;

        LOGGER.info("efetua o registro de um novo usuário");
        usuario = new Usuario(getPayload("cadastro.json"));
        limpar(usuario);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(200,response.statusCode(),"Não foi possivel realizar o cadastro do usuário");

        Object id = DbUtils.buscarValor("SELECT " + usuario.colunaId() + " FROM public." + usuario.tabela()
                + " WHERE cpf = ?", usuario.getCpf());
        assertNotNull(id, "Usuário cadastrado não encontrado no banco");
        usuario.setId(((Number) id).intValue());

        LOGGER.info("efetua o login e valida a resposta");
        response = fillFormAndGet(usuario,caminho + "/login");
        assertEquals(200,response.statusCode(),"Não foi possível efetuar o login com a entidade criada");

        LOGGER.info("efetua as alterações e aguarda o sucesso da operação");
        usuario.setCpf("01234567890");
        usuario.setEmail("TesteEdicao@123.com");
        usuario.setNome("Usuario Editado"); // nome exige no mínimo 8 caracteres
        // Limpa só os campos alterados: limpar() também apagaria pelo login, que é o do próprio usuário.
        cleanBefore(usuario,"cpf",usuario.getCpf());
        cleanBefore(usuario,"email",usuario.getEmail());
        response = putAndGet(usuario,caminho); // putAndGet já concatena "/" + id
        assertEquals(200,response.statusCode(),"Não foi possível alterar a entidade");

        LOGGER.info("efetua a remoção do usuário do sistema e aguarda o sucesso");
        response = delete(usuario,caminho);
        assertEquals(204,response.statusCode(),"Não foi possível apagar a entidade");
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

    //testa a troca de senha com dados inválidos, pelo próprio usuário e pelo administrador.
    @Test
    public void alterarSenha(){
        Response response;
        Usuario usuario;
        Usuario outroUsuario;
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

        outroUsuario = new Usuario(getPayload("cadastro.json"));
        outroUsuario.setCpf("03842539622");
        outroUsuario.setEmail("outro.usuario@inovatech.com");
        outroUsuario.setNomeUsuario("outrousuario");
        limpar(outroUsuario);
        response = fillFormAndGet(outroUsuario, caminho + "/cadastro");
        assertEquals(200, response.statusCode(), "Não foi possível criar a segunda entidade necessária para o teste");
        buscarId(outroUsuario);

        LOGGER.info("Tenta alterar a senha sem token e aguarda o erro");
        response = alterarSenha(usuario.getId(), "", senhaOriginal, "NovaSenha@1", "NovaSenha@1");
        assertEquals(401, response.statusCode(), "Senha alterada sem autenticação");

        LOGGER.info("Tenta alterar a senha informando a senha atual incorreta");
        response = alterarSenha(usuario.getId(), token, "Errada@123", "NovaSenha@1", "NovaSenha@1");
        assertEquals(400, response.statusCode(), "Senha alterada com a senha atual incorreta");

        LOGGER.info("Tenta alterar a senha sem informar a senha atual");
        response = alterarSenha(usuario.getId(), token, null, "NovaSenha@1", "NovaSenha@1");
        assertEquals(400, response.statusCode(), "Usuário comum alterou a senha sem informar a senha atual");

        LOGGER.info("Tenta alterar a senha com a confirmação diferente da nova senha");
        response = alterarSenha(usuario.getId(), token, senhaOriginal, "NovaSenha@1", "OutraSenha@1");
        assertEquals(400, response.statusCode(), "Senha alterada com a confirmação diferente");

        LOGGER.info("Tenta alterar para uma senha fraca");
        response = alterarSenha(usuario.getId(), token, senhaOriginal, "fraca", "fraca");
        assertEquals(400, response.statusCode(), "Senha alterada para uma senha fraca");

        LOGGER.info("Tenta alterar a senha de outro usuário sem ser administrador");
        response = alterarSenha(outroUsuario.getId(), token, outroUsuario.getSenha(), "NovaSenha@1", "NovaSenha@1");
        assertEquals(403, response.statusCode(), "Usuário comum alterou a senha de outro usuário");

        LOGGER.info("Garante que as tentativas inválidas não alteraram a senha");
        response = fillFormAndGet(usuario, caminho + "/login");
        assertEquals(200, response.statusCode(), "A senha original deixou de funcionar após tentativas inválidas");

        LOGGER.info("Altera a própria senha corretamente e aguarda o sucesso");
        response = alterarSenha(usuario.getId(), token, senhaOriginal, "NovaSenha@1", "NovaSenha@1");
        assertEquals(204, response.statusCode(), "Não foi possível alterar a própria senha");

        LOGGER.info("Valida que a senha antiga não funciona mais e a nova sim");
        response = fillFormAndGet(usuario, caminho + "/login");
        assertEquals(401, response.statusCode(), "A senha antiga continua funcionando após a alteração");
        usuario.setSenha("NovaSenha@1");
        response = fillFormAndGet(usuario, caminho + "/login");
        assertEquals(200, response.statusCode(), "Não foi possível efetuar login com a nova senha");

        LOGGER.info("Administrador altera a senha de outro usuário sem informar a senha atual");
        response = alterarSenha(usuario.getId(), null, null, "SenhaAdmin@1", "SenhaAdmin@1");
        assertEquals(204, response.statusCode(), "Administrador não conseguiu alterar a senha do usuário");
        usuario.setSenha("SenhaAdmin@1");
        response = fillFormAndGet(usuario, caminho + "/login");
        assertEquals(200, response.statusCode(), "Não foi possível efetuar login com a senha definida pelo administrador");

        LOGGER.info("Tenta alterar a senha de um usuário inexistente e aguarda o erro");
        response = alterarSenha(Integer.MAX_VALUE, null, null, "NovaSenha@1", "NovaSenha@1");
        assertEquals(404, response.statusCode(), "Senha alterada para um usuário inexistente");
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

    //testa o cadastro de dois usuários com o mesmo nome de usuário.
    @Test
    public void cadastroUnicidadeNomeUsuario(){
        Response response;
        Usuario usuario;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        usuario = new Usuario(getPayload("cadastro.json"));
        limpar(usuario);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(200,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        LOGGER.info("Tenta cadastrar outra entidade com o mesmo nome de usuário e aguarda o erro");
        usuario.setEmail("Teste123@gmail.com");
        usuario.setCpf("03842539622");
        cleanBefore(usuario,"cpf",usuario.getCpf());
        cleanBefore(usuario,"email",usuario.getEmail());
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de duplicidade de nome de usuário");
    }

    //testa o cadastro de dois usuários com o mesmo e-mail.
    @Test
    public void cadastroUnicidadeEmail(){
        Response response;
        Usuario usuario;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        usuario = new Usuario(getPayload("cadastro.json"));
        limpar(usuario);
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(200,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        LOGGER.info("Tenta cadastrar outra entidade com o mesmo email e aguarda o erro");
        usuario.setCpf("03842539622");
        usuario.setNomeUsuario("Joãozinho1234");
        cleanBefore(usuario,"cpf",usuario.getCpf());
        cleanBefore(usuario,"login_usuario",usuario.getNomeUsuario());
        response = fillFormAndGet(usuario,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de duplicidade de nome de usuário");
    }

}
