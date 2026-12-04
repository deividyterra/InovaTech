package br.ufla.inovatech.service.cases;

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
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PratoAPICasoTeste extends BaseTeste {

    private static final Logger LOGGER = Logger.getLogger(PratoAPICasoTeste.class.getName());
    private static final String caminho = "/prato";
    private final List<Integer> ingredientesCriados = new ArrayList<>();

    public void limpar(Prato prato){
        cleanBefore(prato,"nome",prato.getNome());
    }

    private Integer criarIngrediente(String nome){
        DbUtils.executar("DELETE FROM public.prato_ingrediente WHERE id_ingrediente IN "
                + "(SELECT id_ingrediente FROM public.ingrediente WHERE nome = ?)", nome);
        DbUtils.executar("DELETE FROM public.ingrediente WHERE nome = ?", nome);

        Object id = DbUtils.buscarValor("INSERT INTO public.ingrediente (nome, unidade_medida, quantidade_estoque)"
                + " VALUES (?, 'G', 1000) RETURNING id_ingrediente", nome);
        assertNotNull(id, "Não foi possível criar o ingrediente necessário para o teste");
        ingredientesCriados.add(((Number) id).intValue());
        return ((Number) id).intValue();
    }

    @Override
    @AfterEach
    public void cleanAfter(){
        super.cleanAfter();
        for(Integer id : ingredientesCriados){
            DbUtils.executar("DELETE FROM public.prato_ingrediente WHERE id_ingrediente = ?", id);
            DbUtils.executar("DELETE FROM public.ingrediente WHERE id_ingrediente = ?", id);
        }
        ingredientesCriados.clear();
    }

    private Response consultar(String path){
        return given().when().get(path).then().extract().response();
    }

    private Response consultarSemPermissao(String token){
        return given().config(RestAssured.config()
                        .headerConfig(HeaderConfig.headerConfig().overwriteHeadersWithName("Authorization")))
                .header("Authorization", token)
                .when().get(caminho)
                .then().extract().response();
    }

    @Test
    public void pratoFluxoSimples(){
        Response response;
        Prato prato;
        Integer arroz;
        Integer feijao;
        Integer farofa;
        List<Integer> vinculados;

        LOGGER.info("Cria as entidades necessárias para o teste");
        arroz = criarIngrediente("Ingrediente Teste Arroz");
        feijao = criarIngrediente("Ingrediente Teste Feijao");
        farofa = criarIngrediente("Ingrediente Teste Farofa");

        LOGGER.info("efetua o cadastro de um novo prato");
        prato = new Prato(getPayload("prato.json"));
        limpar(prato);
        prato.adicionarIngrediente(arroz,150);
        prato.adicionarIngrediente(feijao,100);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível realizar o cadastro do prato");
        assertNotNull(prato.getId(),"O cadastro não retornou o id do prato");

        LOGGER.info("consulta o prato cadastrado e valida os ingredientes vinculados");
        response = consultar(caminho + "/" + prato.getId());
        assertEquals(200,response.statusCode(),"Não foi possível consultar o prato cadastrado");
        assertEquals(prato.getNome(),response.jsonPath().getString("nome"),"Nome do prato divergente");
        vinculados = response.jsonPath().getList("ingredientes.idIngrediente",Integer.class);
        assertEquals(2,vinculados.size(),"Quantidade de ingredientes vinculados divergente");
        assertTrue(vinculados.containsAll(List.of(arroz,feijao)),"Ingredientes vinculados divergentes");

        LOGGER.info("consulta a listagem de pratos e valida que o prato está presente");
        response = consultar(caminho);
        assertEquals(200,response.statusCode(),"Não foi possível listar os pratos");
        assertTrue(response.jsonPath().getList("id",Integer.class).contains(prato.getId()),
                "Prato cadastrado não está na listagem");

        LOGGER.info("efetua as alterações e aguarda o sucesso da operação");
        prato.setNome("Prato Teste Editado");
        prato.setPreco(new BigDecimal("45.50"));
        prato.setIngredientes(new ArrayList<>());
        prato.adicionarIngrediente(arroz,200);
        prato.adicionarIngrediente(farofa,50);
        cleanBefore(prato,"nome",prato.getNome());
        response = putAndGet(prato,caminho);
        assertEquals(200,response.statusCode(),"Não foi possível alterar o prato");

        LOGGER.info("valida que os ingredientes foram substituídos e as quantidades atualizadas");
        response = consultar(caminho + "/" + prato.getId());
        assertEquals(200,response.statusCode(),"Não foi possível consultar o prato alterado");
        assertEquals("Prato Teste Editado",response.jsonPath().getString("nome"),"Nome do prato não foi alterado");
        assertEquals(0,new BigDecimal("45.50").compareTo(new BigDecimal(response.jsonPath().getString("preco"))),
                "Preço do prato não foi alterado");
        vinculados = response.jsonPath().getList("ingredientes.idIngrediente",Integer.class);
        assertEquals(2,vinculados.size(),"Quantidade de ingredientes vinculados divergente após a edição");
        assertTrue(vinculados.containsAll(List.of(arroz,farofa)),"Ingredientes não foram substituídos");
        assertFalse(vinculados.contains(feijao),"Ingrediente removido continua vinculado ao prato");
        Object quantidade = DbUtils.buscarValor("SELECT quantidade FROM public.prato_ingrediente"
                + " WHERE id_prato = ? AND id_ingrediente = ?", prato.getId(), arroz);
        assertEquals(0,new BigDecimal("200").compareTo((BigDecimal) quantidade),"Quantidade do ingrediente não foi alterada");

        LOGGER.info("efetua a remoção do prato do sistema e aguarda o sucesso");
        response = delete(prato,caminho);
        assertEquals(204,response.statusCode(),"Não foi possível apagar o prato");

        LOGGER.info("consulta o prato removido e aguarda o erro");
        response = consultar(caminho + "/" + prato.getId());
        assertEquals(404,response.statusCode(),"Prato removido continua disponível para consulta");
    }

    @Test
    public void cadastroCamposObrigatorios(){
        Response response;
        Prato prato;
        Integer arroz;

        LOGGER.info("Cria as entidades necessárias para o teste");
        arroz = criarIngrediente("Ingrediente Teste Arroz");

        LOGGER.info("Tenta efetuar o cadastro de um prato faltando o nome");
        prato = new Prato(getPayload("prato.json"));
        limpar(prato);
        prato.adicionarIngrediente(arroz,150);
        prato.setNome(null);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de obrigatoriedade do campo nome");

        LOGGER.info("Tenta efetuar o cadastro de um prato faltando o preço");
        prato = new Prato(getPayload("prato.json"));
        prato.adicionarIngrediente(arroz,150);
        prato.setPreco(null);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de obrigatoriedade do campo preço");

        LOGGER.info("Tenta efetuar o cadastro de um prato sem ingredientes");
        prato = new Prato(getPayload("prato.json"));
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Prato cadastrado sem nenhum ingrediente vinculado");

        LOGGER.info("Tenta efetuar o cadastro de um prato com ingrediente sem quantidade");
        prato = new Prato(getPayload("prato.json"));
        prato.adicionarIngrediente(arroz,0);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Prato cadastrado com ingrediente sem quantidade");
    }

    @Test
    public void cadastroPrecoInvalido(){
        Response response;
        Prato prato;
        Integer arroz;

        LOGGER.info("Cria as entidades necessárias para o teste");
        arroz = criarIngrediente("Ingrediente Teste Arroz");

        LOGGER.info("Tenta efetuar o cadastro de um prato com preço zerado");
        prato = new Prato(getPayload("prato.json"));
        limpar(prato);
        prato.adicionarIngrediente(arroz,150);
        prato.setPreco(BigDecimal.ZERO);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Prato cadastrado com preço zerado");

        LOGGER.info("Tenta efetuar o cadastro de um prato com preço negativo");
        prato.setPreco(new BigDecimal("-10.00"));
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Prato cadastrado com preço negativo");
    }

    @Test
    public void cadastroIngredienteInvalido(){
        Response response;
        Prato prato;
        Integer arroz;

        LOGGER.info("Cria as entidades necessárias para o teste");
        arroz = criarIngrediente("Ingrediente Teste Arroz");

        LOGGER.info("Tenta efetuar o cadastro de um prato com ingrediente não cadastrado");
        prato = new Prato(getPayload("prato.json"));
        limpar(prato);
        prato.adicionarIngrediente(Integer.MAX_VALUE,150);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Prato cadastrado com ingrediente inexistente");

        LOGGER.info("Tenta efetuar o cadastro de um prato com o mesmo ingrediente repetido");
        prato = new Prato(getPayload("prato.json"));
        prato.adicionarIngrediente(arroz,150);
        prato.adicionarIngrediente(arroz,100);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Prato cadastrado com ingrediente repetido");
    }

    @Test
    public void cadastroUnicidadeNome(){
        Response response;
        Prato prato;
        Prato outroPrato;
        Integer arroz;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        arroz = criarIngrediente("Ingrediente Teste Arroz");
        prato = new Prato(getPayload("prato.json"));
        limpar(prato);
        prato.adicionarIngrediente(arroz,150);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        LOGGER.info("Tenta cadastrar outro prato com o mesmo nome e aguarda o erro");
        outroPrato = new Prato(getPayload("prato.json"));
        outroPrato.adicionarIngrediente(arroz,200);
        response = fillFormAndGet(outroPrato,caminho + "/cadastro");
        assertEquals(400,response.statusCode(),"Erro na validação de duplicidade de nome do prato");
    }

    @Test
    public void edicaoUnicidadeNome(){
        Response response;
        Prato prato;
        Prato outroPrato;
        Integer arroz;

        LOGGER.info("cadastra as entidades necessárias para o teste");
        arroz = criarIngrediente("Ingrediente Teste Arroz");
        prato = new Prato(getPayload("prato.json"));
        limpar(prato);
        prato.adicionarIngrediente(arroz,150);
        response = fillFormAndGet(prato,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar a entidade necessária para o teste");

        outroPrato = new Prato(getPayload("prato.json"));
        outroPrato.setNome("Prato Teste Secundario");
        outroPrato.adicionarIngrediente(arroz,200);
        limpar(outroPrato);
        response = fillFormAndGet(outroPrato,caminho + "/cadastro");
        assertEquals(201,response.statusCode(),"Não foi possível cadastrar a segunda entidade necessária para o teste");

        LOGGER.info("Edita o prato mantendo o próprio nome e aguarda o sucesso");
        prato.setPreco(new BigDecimal("50.00"));
        response = putAndGet(prato,caminho);
        assertEquals(200,response.statusCode(),"Não foi possível editar o prato mantendo o próprio nome");

        LOGGER.info("Tenta alterar o nome para o de outro prato já cadastrado e aguarda o erro");
        outroPrato.setNome(prato.getNome());
        response = putAndGet(outroPrato,caminho);
        assertEquals(400,response.statusCode(),"Prato editado com o nome de outro prato já cadastrado");
    }

    @Test
    public void edicaoRemocaoPratoInexistente(){
        Response response;
        Prato prato;
        Integer arroz;

        LOGGER.info("Cria as entidades necessárias para o teste");
        arroz = criarIngrediente("Ingrediente Teste Arroz");
        prato = new Prato(getPayload("prato.json"));
        limpar(prato);
        prato.adicionarIngrediente(arroz,150);
        prato.setId(Integer.MAX_VALUE);

        LOGGER.info("Tenta consultar um prato inexistente e aguarda o erro");
        response = consultar(caminho + "/" + prato.getId());
        assertEquals(404,response.statusCode(),"Prato inexistente retornado na consulta");

        LOGGER.info("Tenta editar um prato inexistente e aguarda o erro");
        response = putAndGet(prato,caminho);
        assertEquals(404,response.statusCode(),"Prato inexistente foi editado");

        LOGGER.info("Tenta remover um prato inexistente e aguarda o erro");
        response = delete(prato,caminho);
        assertEquals(404,response.statusCode(),"Prato inexistente foi removido");
    }

    @Test
    public void acessoSemPermissao(){
        Response response;
        Usuario usuario;
        String token;

        LOGGER.info("Tenta consultar os pratos sem token e aguarda o erro");
        response = consultarSemPermissao("");
        assertEquals(401,response.statusCode(),"Pratos consultados sem autenticação");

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

        LOGGER.info("Tenta consultar os pratos com um usuário que não é administrador e aguarda o erro");
        response = consultarSemPermissao("Bearer " + token);
        assertEquals(403,response.statusCode(),"Usuário sem perfil de administrador consultou os pratos");
    }

}
