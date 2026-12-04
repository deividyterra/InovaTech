package br.ufla.inovatech.service.cases;

import br.ufla.inovatech.service.entity.Ingrediente;
import br.ufla.inovatech.service.entity.Prato;
import br.ufla.inovatech.service.entity.Usuario;
import br.ufla.inovatech.testeCaixaPreta.BaseTeste;
import br.ufla.inovatech.testeCaixaPreta.DbUtils;
import io.restassured.RestAssured;
import io.restassured.config.HeaderConfig;
import io.restassured.response.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.logging.Logger;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class IngredienteAPICasoTeste extends BaseTeste {

    private static final Logger LOGGER = Logger.getLogger(IngredienteAPICasoTeste.class.getName());
    private static final String caminho = "/ingrediente";
    private static final String nomePrato = "Prato Teste Ingrediente Vinculado";

    //remove do banco ingredientes com o mesmo nome e seus vínculos antes do teste.
    public void limpar(Ingrediente ingrediente){
        DbUtils.executar("DELETE FROM public.prato_ingrediente WHERE id_ingrediente IN "
                + "(SELECT id_ingrediente FROM public.ingrediente WHERE nome = ?)", ingrediente.getNome());
        cleanBefore(ingrediente,"nome",ingrediente.getNome());
    }

    //remove o prato do teste antes de limpar as demais entidades.
    @Override
    @AfterEach
    public void TearDown(){
        DbUtils.executar("DELETE FROM public.prato WHERE nome = ?", nomePrato);
        super.TearDown();
    }

    //faz um GET autenticado como administrador.
    private Response consultar(String path){
        return given().when().get(path).then().extract().response();
    }

    //consulta a listagem de ingredientes usando o token informado.
    private Response consultarSemPermissao(String token){
        return given().config(RestAssured.config()
                        .headerConfig(HeaderConfig.headerConfig().overwriteHeadersWithName("Authorization")))
                .header("Authorization", token)
                .when().get(caminho)
                .then().extract().response();
    }

    //busca direto no banco a quantidade em estoque do ingrediente.
    private BigDecimal quantidadeNoBanco(Ingrediente ingrediente){
        Object quantidade = DbUtils.buscarValor("SELECT quantidade_estoque FROM public.ingrediente"
                + " WHERE id_ingrediente = ?", ingrediente.getId());
        assertNotNull(quantidade, "Ingrediente não encontrado no banco");
        return (BigDecimal) quantidade;
    }

    //testa o cadastro, consulta, listagem, edição e exclusão de um ingrediente.
    @Test
    public void ingredienteFluxoSimples(){
        Response response;
        Ingrediente ingrediente;

        LOGGER.info("efetua o cadastro de um novo ingrediente");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível realizar o cadastro do ingrediente");
        assertNotNull(ingrediente.getId(),"O cadastro não retornou o id do ingrediente");

        LOGGER.info("consulta o ingrediente cadastrado e valida os dados");
        response = consultar(caminho + "/" + ingrediente.getId());
        assertEquals(200,response.statusCode(),"Não foi possível consultar o ingrediente cadastrado");
        assertEquals(ingrediente.getNome(),response.jsonPath().getString("nome"),"Nome do ingrediente divergente");
        assertEquals("KG",response.jsonPath().getString("unidadeMedida"),"Unidade de medida divergente");
        assertNotNull(response.jsonPath().getString("atualizadoEm"),"Data de atualização não informada");

        LOGGER.info("consulta a listagem de ingredientes e valida que o ingrediente está presente");
        response = consultar(caminho);
        assertEquals(200,response.statusCode(),"Não foi possível listar os ingredientes");
        assertTrue(response.jsonPath().getList("id",Integer.class).contains(ingrediente.getId()),
                "Ingrediente cadastrado não está na listagem");

        LOGGER.info("efetua as alterações e aguarda o sucesso da operação");
        ingrediente.setNome("Ingrediente Teste Editado");
        ingrediente.setUnidadeMedida("g");
        ingrediente.setQuantidadeEstoque(new BigDecimal("12.5"));
        cleanBefore(ingrediente,"nome",ingrediente.getNome());
        response = putAndGet(ingrediente,caminho);
        assertEquals(200,response.statusCode(),"Não foi possível alterar o ingrediente");

        LOGGER.info("valida que os dados foram alterados");
        response = consultar(caminho + "/" + ingrediente.getId());
        assertEquals(200,response.statusCode(),"Não foi possível consultar o ingrediente alterado");
        assertEquals("Ingrediente Teste Editado",response.jsonPath().getString("nome"),"Nome do ingrediente não foi alterado");
        assertEquals("G",response.jsonPath().getString("unidadeMedida"),"Unidade de medida não foi alterada");
        assertEquals(0,new BigDecimal("12.5").compareTo(quantidadeNoBanco(ingrediente)),
                "Quantidade em estoque não foi alterada");

        LOGGER.info("efetua a remoção do ingrediente do sistema e aguarda o sucesso");
        response = delete(ingrediente,caminho);
        assertEquals(204,response.statusCode(),"Não foi possível apagar o ingrediente");

        LOGGER.info("consulta o ingrediente removido e aguarda o erro");
        response = consultar(caminho + "/" + ingrediente.getId());
        assertEquals(404,response.statusCode(),"Ingrediente removido continua disponível para consulta");
    }

    //testa se o ingrediente é cadastrado com estoque zero mesmo informando outra quantidade.
    @Test
    public void cadastroQuantidadeInicialZero(){
        Response response;
        Ingrediente ingrediente;

        LOGGER.info("Efetua o cadastro informando uma quantidade em estoque diferente de zero");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        ingrediente.setQuantidadeEstoque(new BigDecimal("50"));
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível realizar o cadastro do ingrediente");

        LOGGER.info("Valida que o ingrediente foi gravado com quantidade zero");
        assertEquals(0,BigDecimal.ZERO.compareTo(quantidadeNoBanco(ingrediente)),
                "Ingrediente cadastrado com quantidade em estoque diferente de zero");
    }

    //testa o cadastro sem nome e sem unidade de medida.
    @Test
    public void cadastroCamposObrigatorios(){
        Response response;
        Ingrediente ingrediente;

        LOGGER.info("Tenta efetuar o cadastro de um ingrediente faltando o nome");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        ingrediente.setNome(null);
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de obrigatoriedade do campo nome");

        LOGGER.info("Tenta efetuar o cadastro de um ingrediente faltando a unidade de medida");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        ingrediente.setUnidadeMedida(null);
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de obrigatoriedade do campo unidade de medida");
    }

    //testa o cadastro com uma unidade de medida que não existe.
    @Test
    public void cadastroUnidadeMedidaInvalida(){
        Response response;
        Ingrediente ingrediente;

        LOGGER.info("Tenta efetuar o cadastro de um ingrediente com unidade de medida inválida");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        ingrediente.setUnidadeMedida("XICARA");
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Ingrediente cadastrado com unidade de medida inválida");
    }

    //testa o cadastro de dois ingredientes com o mesmo nome.
    @Test
    public void cadastroUnicidadeNome(){
        Response response;
        Ingrediente ingrediente;
        Ingrediente outroIngrediente;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        LOGGER.info("Tenta cadastrar outro ingrediente com o mesmo nome e aguarda o erro");
        outroIngrediente = new Ingrediente(getPayload("ingrediente.json"));
        outroIngrediente.setUnidadeMedida("UN");
        response = fillFormAndGet(outroIngrediente,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de duplicidade de nome do ingrediente");
    }

    //testa a edição mantendo o nome e usando o nome de outro ingrediente.
    @Test
    public void edicaoUnicidadeNome(){
        Response response;
        Ingrediente ingrediente;
        Ingrediente outroIngrediente;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        outroIngrediente = new Ingrediente(getPayload("ingrediente.json"));
        outroIngrediente.setNome("Ingrediente Teste Secundario");
        limpar(outroIngrediente);
        response = fillFormAndGet(outroIngrediente,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar a segunda entidade necessária para o teste");

        LOGGER.info("Edita o ingrediente mantendo o próprio nome e aguarda o sucesso");
        ingrediente.setQuantidadeEstoque(new BigDecimal("3"));
        response = putAndGet(ingrediente,caminho);
        assertEquals(200,response.statusCode(),"Não foi possível editar o ingrediente mantendo o próprio nome");

        LOGGER.info("Tenta alterar o nome para o de outro ingrediente já cadastrado e aguarda o erro");
        outroIngrediente.setNome(ingrediente.getNome());
        response = putAndGet(outroIngrediente,caminho);
        assertEquals(400,response.statusCode(),"Ingrediente editado com o nome de outro ingrediente já cadastrado");
    }

    //testa a edição com quantidade negativa e sem quantidade.
    @Test
    public void edicaoQuantidadeInvalida(){
        Response response;
        Ingrediente ingrediente;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        LOGGER.info("Tenta editar o ingrediente com quantidade em estoque negativa");
        ingrediente.setQuantidadeEstoque(new BigDecimal("-1"));
        response = putAndGet(ingrediente,caminho);
        assertEquals(400,response.statusCode(),"Ingrediente editado com quantidade em estoque negativa");

        LOGGER.info("Tenta editar o ingrediente sem informar a quantidade em estoque");
        ingrediente.setQuantidadeEstoque(null);
        response = putAndGet(ingrediente,caminho);
        assertEquals(400,response.statusCode(),"Ingrediente editado sem quantidade em estoque");

        LOGGER.info("Garante que as tentativas inválidas não alteraram a quantidade em estoque");
        assertEquals(0,BigDecimal.ZERO.compareTo(quantidadeNoBanco(ingrediente)),
                "Quantidade em estoque alterada após tentativas inválidas");
    }

    //testa que o ingrediente usado em um prato não pode ser excluído.
    @Test
    public void exclusaoIngredienteVinculadoPrato(){
        Response response;
        Ingrediente ingrediente;
        Prato prato;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        response = fillFormAndGet(ingrediente,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        prato = new Prato(getPayload("prato.json"));
        prato.setNome(nomePrato);
        cleanBefore(prato,"nome",prato.getNome());
        prato.adicionarIngrediente(ingrediente.getId(),150);
        response = fillFormAndGet(prato,"/prato/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar o prato necessário para o teste");

        LOGGER.info("Tenta excluir o ingrediente vinculado a um prato e aguarda o erro");
        response = delete(ingrediente,caminho);
        assertEquals(409,response.statusCode(),"Ingrediente vinculado a um prato foi excluído");
        response = consultar(caminho + "/" + ingrediente.getId());
        assertEquals(200,response.statusCode(),"Ingrediente vinculado a um prato deixou de existir");

        LOGGER.info("Remove o prato e exclui o ingrediente, que não possui mais vínculos");
        response = delete(prato,"/prato");
        assertEquals(204,response.statusCode(),"Não foi possível apagar o prato");
        response = delete(ingrediente,caminho);
        assertEquals(204,response.statusCode(),"Não foi possível apagar o ingrediente sem vínculos");
    }

    //testa consulta, edição e exclusão de um ingrediente inexistente.
    @Test
    public void edicaoRemocaoIngredienteInexistente(){
        Response response;
        Ingrediente ingrediente;

        LOGGER.info("Cria as entidades necessárias para o teste");
        ingrediente = new Ingrediente(getPayload("ingrediente.json"));
        limpar(ingrediente);
        ingrediente.setId(Integer.MAX_VALUE);

        LOGGER.info("Tenta consultar um ingrediente inexistente e aguarda o erro");
        response = consultar(caminho + "/" + ingrediente.getId());
        assertEquals(404,response.statusCode(),"Ingrediente inexistente retornado na consulta");

        LOGGER.info("Tenta editar um ingrediente inexistente e aguarda o erro");
        response = putAndGet(ingrediente,caminho);
        assertEquals(404,response.statusCode(),"Ingrediente inexistente foi editado");

        LOGGER.info("Tenta remover um ingrediente inexistente e aguarda o erro");
        response = delete(ingrediente,caminho);
        assertEquals(404,response.statusCode(),"Ingrediente inexistente foi removido");
    }

    //testa o acesso às rotas de ingrediente sem token e sem ser administrador.
    @Test
    public void acessoSemPermissao(){
        Response response;
        Usuario usuario;
        String token;

        LOGGER.info("Tenta consultar os ingredientes sem token e aguarda o erro");
        response = consultarSemPermissao("");
        assertEquals(401,response.statusCode(),"Ingredientes consultados sem autenticação");

        LOGGER.info("Cria as entidades necessárias para o teste");
        usuario = new Usuario(getPayload("cadastro.json"));
        cleanBefore(usuario,"cpf",usuario.getCpf());
        cleanBefore(usuario,"login_usuario",usuario.getNomeUsuario());
        cleanBefore(usuario,"email",usuario.getEmail());
        response = fillFormAndGet(usuario,"/usuario/cadastro");
        assertEquals(200,response.statusCode(),"Não foi possível criar a entidade necessária para o teste");
        token = response.jsonPath().getString("token");
        Object id = DbUtils.buscarValor("SELECT " + usuario.colunaId() + " FROM public." + usuario.tabela()
                + " WHERE cpf = ?", usuario.getCpf());
        assertNotNull(id,"Usuário cadastrado não encontrado no banco");
        usuario.setId(((Number) id).intValue());

        LOGGER.info("Tenta consultar os ingredientes com um usuário que não é administrador e aguarda o erro");
        response = consultarSemPermissao("Bearer " + token);
        assertEquals(403,response.statusCode(),"Usuário sem perfil de administrador consultou os ingredientes");
    }

}
