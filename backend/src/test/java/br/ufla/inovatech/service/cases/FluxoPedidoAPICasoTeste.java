package br.ufla.inovatech.service.cases;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import br.ufla.inovatech.testeCaixaPreta.BaseTeste;
import br.ufla.inovatech.testeCaixaPreta.DbUtils;
import io.restassured.RestAssured;
import static io.restassured.RestAssured.given;
import io.restassured.config.HeaderConfig;
import io.restassured.path.json.JsonPath;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

public class FluxoPedidoAPICasoTeste extends BaseTeste {

    private static final Logger LOGGER = Logger.getLogger(FluxoPedidoAPICasoTeste.class.getName());
    private static final String caminho = "/pedido";
    private static final String senha = "Teste@123";
    private static final String nomeRisoto = "Prato Fluxo Risoto";
    private static final String nomeSalada = "Prato Fluxo Salada";
    private static final String nomeInativo = "Prato Fluxo Inativo";
    private static final String nomeArroz = "Ingrediente Fluxo Arroz";
    private static final String nomeQueijo = "Ingrediente Fluxo Queijo";
    private static final String prefixoCarga = "fluxocarga";
    private static final int totalUsuariosSimultaneos = 30;
    private static final int GARCOM = 0;
    private static final int OUTRO_GARCOM = 1;
    private static final int CHEF = 2;
    private static final int OUTRO_CHEF = 3;
    private static final int GESTOR = 4;
    private static final int CAIXA = 5;
    private static final String[][] usuarios = {
            {"GARCOM", "71428530185", "garcom"},
            {"GARCOM", "71428530266", "outrogarcom"},
            {"CHEF_COZINHA", "71428530347", "chef"},
            {"CHEF_COZINHA", "71428530428", "outrochef"},
            {"GESTOR_PEDIDOS", "71428530509", "gestor"},
            {"CAIXA", "71428530690", "caixa"}
    };

    private final List<String> tokens = new ArrayList<>();
    private final List<Integer> ids = new ArrayList<>();
    private Integer idRisoto;
    private Integer idSalada;
    private Integer idInativo;
    private Integer idArroz;
    private Integer idQueijo;

    //cria os ingredientes, os pratos e um usuário de cada perfil.
    private void prepararEntidades(){
        removerDados();
        idArroz = inserir("INSERT INTO public.ingrediente (nome, unidade_medida, quantidade_estoque) VALUES (?, 'KG', 1.000)"
                + " RETURNING id_ingrediente", nomeArroz);
        idQueijo = inserir("INSERT INTO public.ingrediente (nome, unidade_medida, quantidade_estoque) VALUES (?, 'G', 500.000)"
                + " RETURNING id_ingrediente", nomeQueijo);
        idRisoto = inserir("INSERT INTO public.prato (nome, preco) VALUES (?, 40.00) RETURNING id_prato", nomeRisoto);
        idSalada = inserir("INSERT INTO public.prato (nome, preco) VALUES (?, 25.00) RETURNING id_prato", nomeSalada);
        idInativo = inserir("INSERT INTO public.prato (nome, preco, ativo) VALUES (?, 30.00, FALSE) RETURNING id_prato", nomeInativo);
        vincular(idRisoto, idArroz, "0.200");
        vincular(idRisoto, idQueijo, "50");
        vincular(idSalada, idQueijo, "100");

        for(String[] u : usuarios){
            criarUsuario(u[0], u[1], u[2]);
        }
    }

    //executa o insert informado e retorna o id gerado.
    private Integer inserir(String sql, Object... params){
        Object id = DbUtils.buscarValor(sql, params);
        assertNotNull(id, "Não foi possível criar a entidade necessária para o teste");
        return ((Number) id).intValue();
    }

    //vincula o ingrediente ao prato com a quantidade usada em uma unidade do prato.
    private void vincular(Integer idPrato, Integer idIngrediente, String quantidade){
        DbUtils.executar("INSERT INTO public.prato_ingrediente (id_prato, id_ingrediente, quantidade) VALUES (?, ?, ?)",
                idPrato, idIngrediente, new BigDecimal(quantidade));
    }

    //cadastra pela API, com o token do administrador, um usuário com o perfil e os dados informados.
    private Response cadastrarUsuario(String perfil, String cpf, String nome, String login, String email){
        Map<String, String> corpo = Map.of(
                "nome", nome,
                "nomeUsuario", login,
                "email", email,
                "senha", senha,
                "cpf", cpf,
                "perfil", perfil);
        Response response = given().contentType("application/json").body(corpo)
                .when().post("/usuario/cadastro").then().extract().response();
        assertEquals(200, response.statusCode(), "Não foi possível criar o usuário " + login + " necessário para o teste");
        return response;
    }

    //cadastra um usuário de teste e guarda o token e o id dele na posição correspondente da lista de usuários.
    private void criarUsuario(String perfil, String cpf, String apelido){
        String nome = "Usuario Fluxo " + Character.toUpperCase(apelido.charAt(0)) + apelido.substring(1);
        Response response = cadastrarUsuario(perfil, cpf, nome, login(apelido), email(apelido));
        Object id = DbUtils.buscarValor("SELECT id_usuario FROM public.usuario WHERE cpf = ?", cpf);
        assertNotNull(id, "Usuário cadastrado não encontrado no banco");
        tokens.add(response.jsonPath().getString("token"));
        ids.add(((Number) id).intValue());
    }

    //retorna o nome de usuário de teste a partir do apelido.
    private String login(String apelido){
        return "fluxo" + apelido;
    }

    //retorna o e-mail de teste a partir do apelido.
    private String email(String apelido){
        return apelido + "@fluxo.inovatech.com";
    }

    //apaga os dados criados pelos testes.
    private void removerDados(){
        String porDados = "cpf = ? OR login_usuario = ? OR email = ?";
        String porCarga = "login_usuario LIKE ?";
        for(String[] u : usuarios){
            removerPedidosDosUsuarios(porDados, u[1], login(u[2]), email(u[2]));
        }
        removerPedidosDosUsuarios(porCarga, prefixoCarga + "%");
        for(String[] u : usuarios){
            DbUtils.executar("DELETE FROM public.usuario WHERE " + porDados, u[1], login(u[2]), email(u[2]));
        }
        DbUtils.executar("DELETE FROM public.usuario WHERE login_usuario LIKE ?", prefixoCarga + "%");
        DbUtils.executar("DELETE FROM public.prato WHERE nome IN (?, ?, ?)", nomeRisoto, nomeSalada, nomeInativo);
        DbUtils.executar("DELETE FROM public.ingrediente WHERE nome IN (?, ?)", nomeArroz, nomeQueijo);
    }

    //apaga os pedidos registrados pelos usuários que atendem à condição e tira as referências a eles em outros registros.
    private void removerPedidosDosUsuarios(String condicao, Object... params){
        String filtro = "(SELECT id_usuario FROM public.usuario WHERE " + condicao + ")";
        DbUtils.executar("DELETE FROM public.pagamento WHERE id_caixa IN " + filtro, params);
        DbUtils.executar("DELETE FROM public.pagamento WHERE id_pedido IN (SELECT id_pedido FROM public.pedido"
                + " WHERE id_garcom IN " + filtro + ")", params);
        DbUtils.executar("DELETE FROM public.pedido WHERE id_garcom IN " + filtro, params);
        DbUtils.executar("UPDATE public.item_pedido SET id_chef = NULL WHERE id_chef IN " + filtro, params);
        DbUtils.executar("UPDATE public.pedido SET id_ultimo_editor = NULL WHERE id_ultimo_editor IN " + filtro, params);
        DbUtils.executar("UPDATE public.pedido SET id_gestor_responsavel = NULL WHERE id_gestor_responsavel IN " + filtro, params);
        DbUtils.executar("UPDATE public.solicitacao_edicao SET id_gestor = NULL WHERE id_gestor IN " + filtro, params);
    }

    //remove tudo o que o teste criou.
    @Override
    @AfterEach
    public void TearDown(){
        removerDados();
        tokens.clear();
        ids.clear();
        idRisoto = null;
        idSalada = null;
        idInativo = null;
        idArroz = null;
        idQueijo = null;
        super.TearDown();
    }

    //retorna o token do usuário criado na posição informada da lista de usuários.
    private String token(int posicao){
        return tokens.get(posicao);
    }

    //retorna o id do usuário criado na posição informada da lista de usuários.
    private Integer id(int posicao){
        return ids.get(posicao);
    }

    //monta uma requisição usando o token informado no lugar do token do administrador.
    private RequestSpecification como(String token){
        return given().config(RestAssured.config()
                        .headerConfig(HeaderConfig.headerConfig().overwriteHeadersWithName("Authorization")))
                .header("Authorization", "Bearer " + token)
                .contentType("application/json");
    }

    //monta um novo item do pedido com o prato, a quantidade e a observação informados.
    private Map<String, Object> item(Integer idPrato, int quantidade, String observacao){
        Map<String, Object> item = new HashMap<>();
        item.put("idPrato", idPrato);
        item.put("quantidade", quantidade);
        item.put("observacao", observacao);
        return item;
    }

    //monta um item que já existe no pedido, para a edição.
    private Map<String, Object> itemExistente(Integer idItem, int quantidade, String observacao){
        Map<String, Object> item = new HashMap<>();
        item.put("id", idItem);
        item.put("quantidade", quantidade);
        item.put("observacao", observacao);
        return item;
    }

    //envia o cadastro de um pedido com o token informado.
    private Response cadastrarPedido(String token, Integer mesa, String comanda, List<Map<String, Object>> itens){
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("numeroMesa", mesa);
        corpo.put("nomeComanda", comanda);
        corpo.put("itens", itens);
        return como(token).body(corpo).when().post(caminho).then().extract().response();
    }

    //cadastra pela API um pedido do garçom para a mesa e exige que ele seja aceito.
    private Response cadastrarPedidoDoGarcom(Integer mesa, List<Map<String, Object>> itens){
        Response response = cadastrarPedido(token(GARCOM), mesa, null, itens);
        assertEquals(201, response.statusCode(), "Não foi possível cadastrar o pedido necessário para o teste: " + response.asString());
        return response;
    }

    //envia a edição do pedido com a lista completa de itens.
    private Response editarPedido(String token, Integer idPedido, List<Map<String, Object>> itens){
        return como(token).body(Map.of("itens", itens)).when().put(caminho + "/" + idPedido).then().extract().response();
    }

    //envia a exclusão do pedido.
    private Response excluirPedido(String token, Integer idPedido){
        return como(token).when().delete(caminho + "/" + idPedido).then().extract().response();
    }

    //envia a solicitação de edição ou de exclusão (tipo "edicao" ou "exclusao") do pedido.
    private Response solicitar(String token, Integer idPedido, String tipo, String descricao){
        return como(token).body(Map.of("descricao", descricao))
                .when().post(caminho + "/" + idPedido + "/solicitacao-" + tipo).then().extract().response();
    }

    //consulta as solicitações pendentes.
    private Response solicitacoesPendentes(String token){
        return como(token).when().get(caminho + "/solicitacoes").then().extract().response();
    }

    //envia a recusa da solicitação.
    private Response recusarSolicitacao(String token, Integer idSolicitacao){
        return como(token).when().put(caminho + "/solicitacao/" + idSolicitacao + "/recusa").then().extract().response();
    }

    //envia a solicitação de edição com a troca de prato do item e/ou o novo nome do cliente.
    private Response solicitarAlteracao(String token, Integer idPedido, Integer idItem, Integer idPratoNovo, String nomeComandaNova){
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("descricao", "Alteração pedida pelo cliente");
        corpo.put("idItem", idItem);
        corpo.put("idPratoNovo", idPratoNovo);
        corpo.put("nomeComandaNova", nomeComandaNova);
        return como(token).body(corpo).when().post(caminho + "/" + idPedido + "/solicitacao-edicao").then().extract().response();
    }

    //envia o aceite da solicitação.
    private Response aceitarSolicitacao(String token, Integer idSolicitacao){
        return como(token).when().put(caminho + "/solicitacao/" + idSolicitacao + "/aceite").then().extract().response();
    }

    //envia a alocação do item ao chef informado.
    private Response alocarChef(String token, Integer idItem, Integer idChef){
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("idChef", idChef);
        return como(token).body(corpo).when().put(caminho + "/item/" + idItem + "/chef").then().extract().response();
    }

    //envia a atualização de status do item do pedido.
    private Response atualizarStatus(String token, Integer idItem, String status){
        return como(token).body(Map.of("status", status)).when().put(caminho + "/item/" + idItem + "/status").then().extract().response();
    }

    //envia o registro de entrega do pedido.
    private Response registrarEntrega(String token, Integer idPedido){
        return como(token).when().put(caminho + "/" + idPedido + "/entrega").then().extract().response();
    }

    //consulta o kanban de pedidos.
    private Response kanban(String token){
        return como(token).when().get(caminho + "/kanban").then().extract().response();
    }

    //consulta as notificações pendentes do usuário dono do token.
    private Response notificacoes(String token){
        return como(token).when().get("/notificacao").then().extract().response();
    }

    //consulta a lista (rota "/entregues") ou o total (rota "/entregues/total") dos pedidos entregues com os filtros.
    private Response entregues(String token, String rota, Map<String, ?> filtros){
        return como(token).queryParams(filtros).when().get(caminho + rota).then().extract().response();
    }

    //retorna a quantidade atual do ingrediente no estoque.
    private BigDecimal estoque(Integer idIngrediente){
        return (BigDecimal) DbUtils.buscarValor("SELECT quantidade_estoque FROM public.ingrediente WHERE id_ingrediente = ?", idIngrediente);
    }

    //altera direto no banco a quantidade do ingrediente no estoque.
    private void definirEstoque(Integer idIngrediente, String quantidade){
        DbUtils.executar("UPDATE public.ingrediente SET quantidade_estoque = ? WHERE id_ingrediente = ?",
                new BigDecimal(quantidade), idIngrediente);
    }

    //compara valores numéricos sem depender da escala (40 e 40.00 são iguais).
    private void assertMesmoValor(String esperado, Object atual, String mensagem){
        assertNotNull(atual, mensagem);
        assertEquals(0, new BigDecimal(esperado).compareTo(new BigDecimal(atual.toString())),
                mensagem + ": esperado " + esperado + ", obtido " + atual);
    }

    //executa uma contagem no banco.
    private int contar(String sql, Object... params){
        return ((Number) DbUtils.buscarValor(sql, params)).intValue();
    }

    //busca direto no banco um valor do pedido.
    private Object valorDoPedido(String coluna, Integer idPedido){
        return DbUtils.buscarValor("SELECT " + coluna + " FROM public.pedido WHERE id_pedido = ?", idPedido);
    }

    //busca direto no banco um valor do item do pedido.
    private Object valorDoItem(String coluna, Integer idItem){
        return DbUtils.buscarValor("SELECT " + coluna + " FROM public.item_pedido WHERE id_item = ?", idItem);
    }

    //conta no histórico as mudanças do pedido (sem item) para o status informado.
    private int contarHistorico(Integer idPedido, String status){
        return contar("SELECT COUNT(*) FROM public.historico_status WHERE id_pedido = ? AND id_item IS NULL"
                + " AND status = ? AND alterado_em IS NOT NULL", idPedido, status);
    }

    //cria direto no banco um pedido no status informado, registrado há alguns minutos, com as datas do fluxo preenchidas.
    private Integer criarPedidoNoBanco(Integer idGarcom, Integer mesa, String comanda, String status, int minutosAtras){
        Integer id = inserir("INSERT INTO public.pedido (id_garcom, numero_mesa, nome_comanda, status, criado_em,"
                        + " confirmado_em, entregue_em, encerrado_em) VALUES (?, ?, ?, ?, NOW() - make_interval(mins => ?),"
                        + " CASE WHEN ? <> 'AGUARDANDO_CONFIRMACAO' THEN NOW() - make_interval(mins => ?) END,"
                        + " CASE WHEN ? IN ('ENTREGUE', 'ENCERRADO') THEN NOW() - make_interval(mins => ?) END,"
                        + " CASE WHEN ? = 'ENCERRADO' THEN NOW() - make_interval(mins => ?) END) RETURNING id_pedido",
                idGarcom, mesa, comanda, status, minutosAtras, status, minutosAtras, status, minutosAtras, status, minutosAtras);
        return id;
    }

    //cria direto no banco um item do pedido com o chef e o status informados.
    private Integer criarItemNoBanco(Integer idPedido, Integer idPrato, int quantidade, String valor, Integer idChef, String status){
        return inserir("INSERT INTO public.item_pedido (id_pedido, id_prato, quantidade, valor_pedido, id_chef, status)"
                + " VALUES (?, ?, ?, ?, ?, ?) RETURNING id_item", idPedido, idPrato, quantidade, new BigDecimal(valor), idChef, status);
    }

    //simula o fim do Tempo de Confirmação colocando direto no banco o pedido em preparo.
    private void colocarEmPreparo(Integer idPedido){
        DbUtils.executar("UPDATE public.pedido SET status = 'EM_PREPARO', confirmado_em = criado_em WHERE id_pedido = ?", idPedido);
    }

    //altera direto no banco o status e o chef do item.
    private void alterarItemNoBanco(Integer idItem, String status, Integer idChef){
        DbUtils.executar("UPDATE public.item_pedido SET status = ?, id_chef = ? WHERE id_item = ?", status, idChef, idItem);
    }

    //espera até 5 segundos o pedido chegar ao status informado.
    private boolean esperarStatus(Integer idPedido, String status){
        long limite = System.currentTimeMillis() + 5000;
        while (!status.equals(valorDoPedido("status", idPedido)) && System.currentTimeMillis() < limite) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return status.equals(valorDoPedido("status", idPedido));
    }

    //calcula os dois dígitos verificadores para formar um CPF válido a partir dos nove primeiros dígitos.
    private String cpfValido(String base){
        StringBuilder cpf = new StringBuilder(base);
        for (int tamanho = 9; tamanho <= 10; tamanho++) {
            int soma = 0;
            for (int i = 0; i < tamanho; i++) {
                soma += (cpf.charAt(i) - '0') * (tamanho + 1 - i);
            }
            int resto = (soma * 10) % 11;
            cpf.append(resto == 10 ? 0 : resto);
        }
        return cpf.toString();
    }

    //monta uma requisição http com o token informado, usada nos testes de acesso simultâneo.
    private HttpRequest.Builder requisicao(String rota, String token){
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(RestAssured.baseURI + rota))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json");
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return builder;
    }

    //espera todas as respostas enviadas em paralelo e retorna o status http de cada uma, na ordem de envio.
    private List<Integer> statusDasRespostas(List<CompletableFuture<HttpResponse<String>>> envios) throws Exception {
        List<Integer> status = new ArrayList<>();
        for (CompletableFuture<HttpResponse<String>> envio : envios) {
            status.add(envio.get(30, TimeUnit.SECONDS).statusCode());
        }
        return status;
    }

    //testa o cadastro do pedido pelo garçom, com o desconto dos ingredientes no estoque e a exibição no kanban.
    @Test
    public void cadastrarPedidoDescontaEstoque(){
        Response response;
        Integer pedido;
        Integer gestorResponsavel;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();

        LOGGER.info("Garçom cadastra um pedido com dois itens e aguarda o sucesso");
        response = cadastrarPedido(token(GARCOM), 21, null, List.of(item(idRisoto, 2, "Sem cebola"), item(idSalada, 1, null)));
        assertEquals(201, response.statusCode(), "Garçom não conseguiu cadastrar o pedido: " + response.asString());
        pedido = response.jsonPath().getInt("id");
        assertEquals("AGUARDANDO_CONFIRMACAO", response.jsonPath().getString("status"), "Pedido aceito não ficou aguardando confirmação");
        assertEquals(List.of("NA_FILA", "NA_FILA"), response.jsonPath().getList("itens.status"), "Itens do pedido não ficaram na fila");
        assertEquals("Sem cebola", response.jsonPath().getString("itens[0].observacao"), "Observação do item não foi gravada");
        assertEquals("Usuario Fluxo Garcom", response.jsonPath().getString("garcom"), "Pedido não foi vinculado ao garçom");
        gestorResponsavel = response.jsonPath().getInt("idGestorResponsavel");
        assertTrue(gestorResponsavel > 0, "Pedido não foi vinculado ao gestor responsável");
        assertEquals("GESTOR_PEDIDOS", DbUtils.buscarValor("SELECT perfil FROM public.usuario WHERE id_usuario = ?", gestorResponsavel),
            "Pedido foi vinculado a um usuário que não é gestor");

        LOGGER.info("Valida no banco o vínculo com o garçom, o valor de cada item e o registro no histórico");
        assertEquals(id(GARCOM), ((Number) valorDoPedido("id_garcom", pedido)).intValue(), "Pedido não registrou o garçom");
        assertEquals(gestorResponsavel, ((Number) valorDoPedido("id_gestor_responsavel", pedido)).intValue(),
            "Pedido não registrou o gestor responsável selecionado");
        assertMesmoValor("80.00", DbUtils.buscarValor("SELECT valor_pedido FROM public.item_pedido WHERE id_pedido = ? AND id_prato = ?",
                pedido, idRisoto), "Valor do item divergente do preço vezes a quantidade");
        assertMesmoValor("25.00", DbUtils.buscarValor("SELECT valor_pedido FROM public.item_pedido WHERE id_pedido = ? AND id_prato = ?",
                pedido, idSalada), "Valor do item divergente do preço vezes a quantidade");
        assertEquals(1, contarHistorico(pedido, "AGUARDANDO_CONFIRMACAO"), "Registro do pedido não entrou no histórico");

        LOGGER.info("Valida que os ingredientes de todos os itens foram descontados do estoque");
        assertMesmoValor("0.600", estoque(idArroz), "Arroz não foi descontado do estoque");
        assertMesmoValor("300", estoque(idQueijo), "Queijo não foi descontado do estoque somando os dois pratos");

        LOGGER.info("Valida que o pedido aparece no kanban na coluna Aguardando Confirmação");
        response = kanban(token(CHEF));
        assertEquals(200, response.statusCode(), "Não foi possível consultar o kanban");
        assertTrue(response.jsonPath().getList("find { it.status == 'AGUARDANDO_CONFIRMACAO' }.pedidos.id", Integer.class).contains(pedido),
                "Pedido cadastrado não apareceu no kanban");

        LOGGER.info("Garçom cadastra um pedido para uma comanda, sem informar a mesa");
        response = cadastrarPedido(token(GARCOM), null, "Joana", List.of(item(idSalada, 1, null)));
        assertEquals(201, response.statusCode(), "Pedido para comanda não foi aceito");
        assertEquals("Joana", response.jsonPath().getString("nomeComanda"), "Comanda do pedido divergente");
        assertTrue(response.jsonPath().getInt("idGestorResponsavel") > 0,
            "Pedido subsequente não foi vinculado a um gestor responsável");
        assertMesmoValor("200", estoque(idQueijo), "Queijo não foi descontado no pedido da comanda");
    }

    //testa a recusa do pedido inteiro quando algum item está indisponível, sem registrar nada nem alterar o estoque.
    @Test
    public void cadastrarPedidoComItemIndisponivel(){
        Response response;
        String mensagem;

        LOGGER.info("Cria as entidades necessárias para o teste, com arroz suficiente para só um risoto");
        prepararEntidades();
        definirEstoque(idArroz, "0.300");

        LOGGER.info("Tenta cadastrar mais risotos do que o estoque de arroz permite e aguarda a recusa");
        response = cadastrarPedido(token(GARCOM), 22, null, List.of(item(idRisoto, 2, null)));
        assertEquals(409, response.statusCode(), "Pedido aceito com estoque insuficiente");
        mensagem = response.jsonPath().getString("message");
        assertNotNull(mensagem, "Recusa sem mensagem para o garçom");
        assertTrue(mensagem.contains("não foi registrado"), "Recusa não informa que o pedido não foi registrado: " + mensagem);
        assertTrue(mensagem.contains(nomeRisoto) && mensagem.contains(nomeArroz),
                "Recusa não informa o item e o ingrediente em falta: " + mensagem);

        LOGGER.info("Tenta cadastrar o mesmo prato em dois itens que, somados, passam do estoque e aguarda a recusa");
        response = cadastrarPedido(token(GARCOM), 22, null, List.of(item(idRisoto, 1, "Ao ponto"), item(idRisoto, 1, "Bem passado")));
        assertEquals(409, response.statusCode(), "Pedido aceito sem somar os ingredientes de todos os itens");

        LOGGER.info("Tenta cadastrar um item disponível junto com um prato indisponível e aguarda a recusa do pedido inteiro");
        response = cadastrarPedido(token(GARCOM), 22, null, List.of(item(idSalada, 1, null), item(idInativo, 1, null)));
        assertEquals(409, response.statusCode(), "Pedido aceito com um prato indisponível");
        mensagem = response.jsonPath().getString("message");
        assertTrue(mensagem.contains(nomeInativo), "Recusa não informa o prato indisponível: " + mensagem);
        assertFalse(mensagem.contains(nomeSalada), "Item disponível foi apontado como causa da recusa: " + mensagem);

        LOGGER.info("Valida que nenhum pedido foi registrado e que o estoque não mudou");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.pedido WHERE id_garcom = ?", id(GARCOM)), "Pedido recusado foi registrado");
        assertMesmoValor("0.300", estoque(idArroz), "Estoque de arroz mudou com o pedido recusado");
        assertMesmoValor("500", estoque(idQueijo), "Estoque de queijo mudou com o pedido recusado");
    }

    //testa o cadastro com dados inválidos, prato inexistente e usuários sem permissão.
    @Test
    public void cadastrarPedidoInvalido(){
        Response response;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();

        LOGGER.info("Tenta cadastrar sem mesa e sem comanda e aguarda o erro");
        response = cadastrarPedido(token(GARCOM), null, null, List.of(item(idSalada, 1, null)));
        assertEquals(400, response.statusCode(), "Pedido aceito sem mesa e sem comanda");
        response = cadastrarPedido(token(GARCOM), null, "   ", List.of(item(idSalada, 1, null)));
        assertEquals(400, response.statusCode(), "Pedido aceito com a comanda em branco");

        LOGGER.info("Tenta cadastrar sem itens, com quantidade zero e com mesa negativa e aguarda o erro");
        response = cadastrarPedido(token(GARCOM), 23, null, List.of());
        assertEquals(400, response.statusCode(), "Pedido aceito sem itens");
        response = cadastrarPedido(token(GARCOM), 23, null, List.of(item(idSalada, 0, null)));
        assertEquals(400, response.statusCode(), "Pedido aceito com quantidade zero");
        response = cadastrarPedido(token(GARCOM), -1, null, List.of(item(idSalada, 1, null)));
        assertEquals(400, response.statusCode(), "Pedido aceito com mesa negativa");

        LOGGER.info("Tenta cadastrar um prato inexistente e aguarda o erro");
        response = cadastrarPedido(token(GARCOM), 23, null, List.of(item(Integer.MAX_VALUE, 1, null)));
        assertEquals(404, response.statusCode(), "Pedido aceito com prato inexistente");

        LOGGER.info("Tenta cadastrar com um chef de cozinha e sem token e aguarda o erro");
        response = cadastrarPedido(token(CHEF), 23, null, List.of(item(idSalada, 1, null)));
        assertEquals(403, response.statusCode(), "Chef de cozinha cadastrou um pedido");
        response = cadastrarPedido("", 23, null, List.of(item(idSalada, 1, null)));
        assertEquals(401, response.statusCode(), "Pedido cadastrado sem autenticação");

        LOGGER.info("Garante que as tentativas inválidas não registraram pedido nem mexeram no estoque");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.pedido WHERE id_garcom IN (?, ?)", id(GARCOM), id(CHEF)),
                "Pedido inválido foi registrado");
        assertMesmoValor("500", estoque(idQueijo), "Estoque mudou com pedidos inválidos");
    }

    //testa vários pedidos chegando ao mesmo tempo para o último risoto: só um pode ser aceito e o estoque não fica negativo.
    @Test
    public void cadastrosSimultaneosNaoDeixamEstoqueNegativo() throws Exception {
        List<CompletableFuture<HttpResponse<String>>> envios = new ArrayList<>();
        List<Integer> status;
        HttpClient cliente;
        String corpo;

        LOGGER.info("Cria as entidades necessárias para o teste, com arroz suficiente para só um risoto");
        prepararEntidades();
        definirEstoque(idArroz, "0.200");

        LOGGER.info("Envia cinco pedidos de um risoto ao mesmo tempo");
        cliente = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
        corpo = "{\"numeroMesa\":24,\"itens\":[{\"idPrato\":" + idRisoto + ",\"quantidade\":1}]}";
        for (int i = 0; i < 5; i++) {
            envios.add(cliente.sendAsync(requisicao(caminho, token(GARCOM)).POST(HttpRequest.BodyPublishers.ofString(corpo)).build(),
                    HttpResponse.BodyHandlers.ofString()));
        }
        status = statusDasRespostas(envios);

        LOGGER.info("Valida que só um pedido foi aceito e os outros foram recusados por falta de estoque");
        assertEquals(1, Collections.frequency(status, 201), "Quantidade de pedidos aceitos divergente: " + status);
        assertEquals(4, Collections.frequency(status, 409), "Quantidade de pedidos recusados divergente: " + status);
        assertEquals(1, contar("SELECT COUNT(*) FROM public.pedido WHERE id_garcom = ?", id(GARCOM)), "Mais de um pedido foi registrado");
        assertMesmoValor("0", estoque(idArroz), "Estoque de arroz divergente após os pedidos simultâneos");
    }

    //testa a edição do gestor com ajuste de estoque e aviso ao garçom.
    @Test
    public void editarPedidoAjustaEstoqueENotificaGarcom(){
        Response response;
        Integer pedido;
        Integer itemRisoto;
        Integer itemSalada;
        String notificacao;

        LOGGER.info("Cria as entidades necessárias e um pedido com dois risotos e uma salada");
        prepararEntidades();
        response = cadastrarPedidoDoGarcom(25, List.of(item(idRisoto, 2, null), item(idSalada, 1, null)));
        pedido = response.jsonPath().getInt("id");
        itemRisoto = response.jsonPath().getInt("itens[0].id");
        itemSalada = response.jsonPath().getInt("itens[1].id");

        LOGGER.info("Garçom solicita a edição e o gestor recebe o aviso");
        response = solicitar(token(GARCOM), pedido, "edicao", "Tirar um risoto e trocar a salada por duas");
        assertEquals(201, response.statusCode(), "Não foi possível solicitar a edição do pedido");
        notificacao = "find { it.tipo == 'SOLICITACAO_EDICAO' && it.idPedido == " + pedido + " }";
        assertNotNull(notificacoes(token(GESTOR)).jsonPath().get(notificacao), "Gestor não foi avisado da solicitação");

        LOGGER.info("Muda o preço do risoto para validar que o item já registrado mantém o preço antigo");
        DbUtils.executar("UPDATE public.prato SET preco = 99.00 WHERE id_prato = ?", idRisoto);

        LOGGER.info("Gestor reduz o risoto para um, remove a salada e inclui um novo item com duas saladas");
        response = editarPedido(token(GESTOR), pedido, List.of(itemExistente(itemRisoto, 1, "Sem sal"), item(idSalada, 2, null)));
        assertEquals(200, response.statusCode(), "Gestor não conseguiu editar o pedido: " + response.asString());
        assertEquals(List.of(nomeRisoto, nomeSalada), response.jsonPath().getList("itens.prato"), "Itens do pedido editado divergentes");
        assertEquals(1, response.jsonPath().getInt("itens[0].quantidade"), "Quantidade do item alterado divergente");
        assertEquals("Sem sal", response.jsonPath().getString("itens[0].observacao"), "Observação do item alterado divergente");
        assertEquals("NA_FILA", response.jsonPath().getString("itens[1].status"), "Novo item não entrou na fila");
        assertEquals("AGUARDANDO_CONFIRMACAO", response.jsonPath().getString("status"), "Status do pedido mudou com a edição");

        LOGGER.info("Valida no banco o item removido e os valores pelo preço de cada momento");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.item_pedido WHERE id_item = ?", itemSalada), "Item removido continua no pedido");
        assertMesmoValor("40.00", valorDoItem("valor_pedido", itemRisoto), "Item alterado não manteve o preço do registro do pedido");
        assertMesmoValor("50.00", DbUtils.buscarValor("SELECT valor_pedido FROM public.item_pedido WHERE id_pedido = ? AND id_prato = ?",
                pedido, idSalada), "Novo item não usou o preço vigente do prato");

        LOGGER.info("Valida que o estoque foi ajustado só pela diferença entre antes e depois da edição");
        assertMesmoValor("0.800", estoque(idArroz), "Arroz do risoto removido não voltou ao estoque");
        assertMesmoValor("250", estoque(idQueijo), "Queijo não foi ajustado pela diferença da edição");

        LOGGER.info("Valida o registro do gestor responsável e a resposta da solicitação");
        assertEquals(id(GESTOR), ((Number) valorDoPedido("id_ultimo_editor", pedido)).intValue(), "Edição não registrou o gestor");
        assertEquals(id(GESTOR), ((Number) valorDoPedido("id_gestor_responsavel", pedido)).intValue(),
            "Edição não atualizou o gestor responsável pelo pedido");
        assertNotNull(valorDoPedido("editado_em", pedido), "Edição não registrou a data");
        assertEquals("ACEITA", DbUtils.buscarValor("SELECT status FROM public.solicitacao_edicao WHERE id_pedido = ?", pedido),
                "Solicitação de edição não foi aceita");
        assertEquals(id(GESTOR), ((Number) DbUtils.buscarValor("SELECT id_gestor FROM public.solicitacao_edicao WHERE id_pedido = ?"
                + " AND respondida_em IS NOT NULL", pedido)).intValue(), "Resposta da solicitação não registrou o gestor e a data");

        LOGGER.info("Valida que o garçom foi avisado da edição e que o aviso de solicitação saiu do gestor");
        response = notificacoes(token(GARCOM));
        notificacao = "find { it.tipo == 'PEDIDO_EDITADO' && it.idPedido == " + pedido + " }.mensagem";
        assertNotNull(response.jsonPath().getString(notificacao), "Garçom não foi avisado da edição");
        assertTrue(response.jsonPath().getString(notificacao).contains("Mesa 25"), "Aviso de edição não informa a mesa");
        assertTrue(response.jsonPath().getString(notificacao).contains("Usuario Fluxo Gestor"), "Aviso de edição não informa o gestor");
        assertNull(notificacoes(token(GESTOR)).jsonPath().get("find { it.tipo == 'SOLICITACAO_EDICAO' && it.idPedido == " + pedido + " }"),
                "Solicitação respondida continua pendente para o gestor");
    }

    //testa a edição recusada por falta de estoque, com dados inválidos, por quem não é gestor e de pedido encerrado.
    @Test
    public void editarPedidoInvalido(){
        Response response;
        Integer pedido;
        Integer itemRisoto;
        Integer outroItem;
        Integer encerrado;
        Map<String, Object> trocaDePrato;

        LOGGER.info("Cria as entidades necessárias e dois pedidos");
        prepararEntidades();
        response = cadastrarPedidoDoGarcom(26, List.of(item(idRisoto, 1, null)));
        pedido = response.jsonPath().getInt("id");
        itemRisoto = response.jsonPath().getInt("itens[0].id");
        outroItem = cadastrarPedidoDoGarcom(27, List.of(item(idSalada, 1, null))).jsonPath().getInt("itens[0].id");
        definirEstoque(idArroz, "0.100");

        LOGGER.info("Tenta aumentar o risoto além do estoque e aguarda a recusa sem alterar nada");
        response = editarPedido(token(GESTOR), pedido, List.of(itemExistente(itemRisoto, 2, null)));
        assertEquals(409, response.statusCode(), "Edição aceita com estoque insuficiente");
        assertTrue(response.jsonPath().getString("message").contains(nomeArroz), "Recusa não informa o ingrediente em falta");
        assertEquals(1, ((Number) valorDoItem("quantidade", itemRisoto)).intValue(), "Item mudou com a edição recusada");
        assertMesmoValor("0.100", estoque(idArroz), "Estoque mudou com a edição recusada");

        LOGGER.info("Tenta editar com item de outro pedido, novo item sem prato, item repetido e troca de prato e aguarda o erro");
        response = editarPedido(token(GESTOR), pedido, List.of(itemExistente(outroItem, 1, null)));
        assertEquals(404, response.statusCode(), "Edição aceitou item de outro pedido");
        response = editarPedido(token(GESTOR), pedido, List.of(item(null, 1, null)));
        assertEquals(400, response.statusCode(), "Edição aceitou novo item sem prato");
        response = editarPedido(token(GESTOR), pedido, List.of(itemExistente(itemRisoto, 1, null), itemExistente(itemRisoto, 1, null)));
        assertEquals(400, response.statusCode(), "Edição aceitou o mesmo item duas vezes");
        trocaDePrato = itemExistente(itemRisoto, 1, null);
        trocaDePrato.put("idPrato", idSalada);
        response = editarPedido(token(GESTOR), pedido, List.of(trocaDePrato));
        assertEquals(400, response.statusCode(), "Edição trocou o prato de um item existente");

        LOGGER.info("Tenta deixar o pedido sem itens e aguarda o erro");
        response = editarPedido(token(GESTOR), pedido, List.of());
        assertEquals(400, response.statusCode(), "Pedido ficou sem itens na edição");

        LOGGER.info("Tenta editar com o garçom, sem token e um pedido inexistente e aguarda o erro");
        response = editarPedido(token(GARCOM), pedido, List.of(itemExistente(itemRisoto, 1, "Sem sal")));
        assertEquals(403, response.statusCode(), "Garçom editou o pedido diretamente");
        response = editarPedido("", pedido, List.of(itemExistente(itemRisoto, 1, "Sem sal")));
        assertEquals(401, response.statusCode(), "Pedido editado sem autenticação");
        response = editarPedido(token(GESTOR), Integer.MAX_VALUE, List.of(item(idSalada, 1, null)));
        assertEquals(404, response.statusCode(), "Edição aceita para pedido inexistente");

        LOGGER.info("Tenta alterar a observação de um item que já está em preparo e aguarda o erro");
        colocarEmPreparo(pedido);
        alterarItemNoBanco(itemRisoto, "EM_PREPARO", id(CHEF));
        response = editarPedido(token(GESTOR), pedido, List.of(itemExistente(itemRisoto, 1, "Sem sal")));
        assertEquals(409, response.statusCode(), "Item em preparo foi alterado");

        LOGGER.info("Tenta editar um pedido encerrado e aguarda o erro");
        encerrado = criarPedidoNoBanco(id(GARCOM), 28, null, "ENCERRADO", 30);
        criarItemNoBanco(encerrado, idSalada, 1, "25.00", id(CHEF), "PRONTO");
        response = editarPedido(token(GESTOR), encerrado, List.of(item(idSalada, 2, null)));
        assertEquals(409, response.statusCode(), "Pedido encerrado foi editado");

        LOGGER.info("Garante que nenhuma tentativa registrou edição");
        assertNull(valorDoPedido("id_ultimo_editor", pedido), "Tentativa inválida registrou edição no pedido");
        assertNull(valorDoPedido("id_ultimo_editor", encerrado), "Pedido encerrado registrou edição");
        assertMesmoValor("0.100", estoque(idArroz), "Estoque mudou com as edições inválidas");
    }

    //testa a mudança de status do pedido na cozinha após a edição.
    @Test
    public void editarPedidoNaCozinhaAtualizaStatus(){
        Response response;
        Integer pedido;
        Integer itemSalada;
        Integer itemRisoto;
        Integer novoItem;

        LOGGER.info("Cria as entidades necessárias e um pedido em preparo com um item pronto e outro na fila");
        prepararEntidades();
        response = cadastrarPedidoDoGarcom(29, List.of(item(idSalada, 1, null), item(idRisoto, 1, null)));
        pedido = response.jsonPath().getInt("id");
        itemSalada = response.jsonPath().getInt("itens[0].id");
        itemRisoto = response.jsonPath().getInt("itens[1].id");
        colocarEmPreparo(pedido);
        alterarItemNoBanco(itemSalada, "PRONTO", id(CHEF));

        LOGGER.info("Gestor remove o item que estava na fila e o pedido fica pronto");
        response = editarPedido(token(GESTOR), pedido, List.of(itemExistente(itemSalada, 1, null)));
        assertEquals(200, response.statusCode(), "Gestor não conseguiu editar o pedido em preparo: " + response.asString());
        assertEquals("PRONTO", response.jsonPath().getString("status"), "Pedido só com itens prontos não ficou pronto");
        assertEquals("PRONTO", valorDoPedido("status", pedido), "Status pronto não foi gravado");
        assertEquals(1, contarHistorico(pedido, "PRONTO"), "Mudança para pronto não entrou no histórico");
        assertNotNull(notificacoes(token(GARCOM)).jsonPath().get("find { it.tipo == 'PEDIDO_PRONTO' && it.idPedido == " + pedido + " }"),
                "Garçom não foi avisado do pedido pronto");
        assertMesmoValor("1.000", estoque(idArroz), "Arroz do item removido não voltou ao estoque");

        LOGGER.info("Gestor inclui um novo item no pedido pronto e ele volta para Em Preparo");
        response = editarPedido(token(GESTOR), pedido, List.of(itemExistente(itemSalada, 1, null), item(idRisoto, 1, "Para viagem")));
        assertEquals(200, response.statusCode(), "Gestor não conseguiu incluir item no pedido pronto");
        assertEquals("EM_PREPARO", response.jsonPath().getString("status"), "Pedido com item novo não voltou para Em Preparo");
        assertEquals(1, contarHistorico(pedido, "EM_PREPARO"), "Volta para Em Preparo não entrou no histórico");
        novoItem = response.jsonPath().getInt("itens.find { it.prato == '" + nomeRisoto + "' }.id");
        assertEquals("NA_FILA", valorDoItem("status", novoItem), "Novo item não entrou na fila");
        assertMesmoValor("0.800", estoque(idArroz), "Arroz do novo item não foi descontado");

        LOGGER.info("Tenta alterar a quantidade do item que já está pronto e aguarda o erro");
        response = editarPedido(token(GESTOR), pedido, List.of(itemExistente(itemSalada, 2, null), itemExistente(novoItem, 1, "Para viagem")));
        assertEquals(409, response.statusCode(), "Item pronto teve a quantidade alterada");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.item_pedido WHERE id_item = ?", itemRisoto), "Item removido voltou ao pedido");
    }

    //testa a solicitação de exclusão do garçom, a exclusão feita pelo gestor e que os ingredientes não voltam ao estoque.
    @Test
    public void excluirPedidoSolicitadoPeloGarcom(){
        Response response;
        Integer pedido;
        String solicitacao;
        String notificacao;

        LOGGER.info("Cria as entidades necessárias e um pedido com um risoto");
        prepararEntidades();
        pedido = cadastrarPedidoDoGarcom(30, List.of(item(idRisoto, 1, null))).jsonPath().getInt("id");

        LOGGER.info("Garçom solicita a exclusão durante o Tempo de Confirmação");
        response = solicitar(token(GARCOM), pedido, "exclusao", "Cliente desistiu do pedido");
        assertEquals(201, response.statusCode(), "Não foi possível solicitar a exclusão do pedido");
        assertEquals("EXCLUSAO", response.jsonPath().getString("tipo"), "Solicitação não ficou com o tipo exclusão");
        assertEquals("PENDENTE", response.jsonPath().getString("status"), "Solicitação de exclusão não ficou pendente");
        assertEquals("EXCLUSAO", DbUtils.buscarValor("SELECT tipo FROM public.solicitacao_edicao WHERE id_pedido = ?", pedido),
                "Solicitação de exclusão não foi gravada");

        LOGGER.info("Valida que o gestor vê a solicitação na lista de pendentes e recebe o aviso");
        response = solicitacoesPendentes(token(GESTOR));
        assertEquals(200, response.statusCode(), "Gestor não conseguiu consultar as solicitações pendentes");
        solicitacao = "find { it.idPedido == " + pedido + " }";
        assertEquals("EXCLUSAO", response.jsonPath().getString(solicitacao + ".tipo"), "Solicitação de exclusão não aparece ao gestor");
        assertEquals("Usuario Fluxo Garcom", response.jsonPath().getString(solicitacao + ".garcom"), "Solicitação não informa o garçom");
        notificacao = "find { it.tipo == 'SOLICITACAO_EDICAO' && it.idPedido == " + pedido + " }.mensagem";
        response = notificacoes(token(GESTOR));
        assertNotNull(response.jsonPath().getString(notificacao), "Gestor não foi avisado da solicitação de exclusão");
        assertTrue(response.jsonPath().getString(notificacao).contains("exclusão"), "Aviso não informa que é uma exclusão");
        assertTrue(response.jsonPath().getString(notificacao).contains("Cliente desistiu do pedido"), "Aviso não traz o motivo");

        LOGGER.info("Gestor exclui o pedido e aguarda o sucesso");
        response = excluirPedido(token(GESTOR), pedido);
        assertEquals(204, response.statusCode(), "Gestor não conseguiu excluir o pedido");

        LOGGER.info("Valida que o pedido, os itens, o histórico e a solicitação foram apagados");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.pedido WHERE id_pedido = ?", pedido), "Pedido excluído continua no banco");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.item_pedido WHERE id_pedido = ?", pedido), "Itens do pedido excluído continuam no banco");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.historico_status WHERE id_pedido = ?", pedido), "Histórico do pedido excluído continua");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.solicitacao_edicao WHERE id_pedido = ?", pedido), "Solicitação do pedido excluído continua");

        LOGGER.info("Valida que os ingredientes do pedido excluído não voltaram ao estoque");
        assertMesmoValor("0.800", estoque(idArroz), "Arroz voltou ao estoque com a exclusão do pedido");
        assertMesmoValor("450", estoque(idQueijo), "Queijo voltou ao estoque com a exclusão do pedido");

        LOGGER.info("Valida que o pedido saiu do kanban e que excluir de novo retorna não encontrado");
        assertFalse(kanban(token(GESTOR)).jsonPath().getList("pedidos.flatten().id", Integer.class).contains(pedido),
                "Pedido excluído continua no kanban");
        response = excluirPedido(token(GESTOR), pedido);
        assertEquals(404, response.statusCode(), "Pedido excluído foi encontrado de novo");
    }

    //testa a exclusão de pedido encerrado e por quem não é gestor, e a exclusão de pedido que já está em preparo.
    @Test
    public void excluirPedidoInvalido(){
        Response response;
        Integer encerrado;
        Integer emPreparo;

        LOGGER.info("Cria as entidades necessárias, um pedido encerrado e um em preparo");
        prepararEntidades();
        encerrado = criarPedidoNoBanco(id(GARCOM), 31, null, "ENCERRADO", 30);
        criarItemNoBanco(encerrado, idRisoto, 1, "40.00", id(CHEF), "PRONTO");
        emPreparo = criarPedidoNoBanco(id(GARCOM), 32, null, "EM_PREPARO", 10);
        criarItemNoBanco(emPreparo, idRisoto, 1, "40.00", id(CHEF), "EM_PREPARO");

        LOGGER.info("Tenta excluir o pedido encerrado e aguarda o erro");
        response = excluirPedido(token(GESTOR), encerrado);
        assertEquals(409, response.statusCode(), "Pedido encerrado foi excluído");
        assertEquals(1, contar("SELECT COUNT(*) FROM public.pedido WHERE id_pedido = ?", encerrado), "Pedido encerrado sumiu do banco");

        LOGGER.info("Tenta excluir com o garçom, com o caixa e sem token e aguarda o erro");
        assertEquals(403, excluirPedido(token(GARCOM), emPreparo).statusCode(), "Garçom excluiu o pedido diretamente");
        assertEquals(403, excluirPedido(token(CAIXA), emPreparo).statusCode(), "Caixa excluiu um pedido");
        assertEquals(401, excluirPedido("", emPreparo).statusCode(), "Pedido excluído sem autenticação");

        LOGGER.info("Gestor exclui o pedido em preparo, que ainda não foi encerrado");
        response = excluirPedido(token(GESTOR), emPreparo);
        assertEquals(204, response.statusCode(), "Gestor não conseguiu excluir pedido em preparo");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.pedido WHERE id_pedido = ?", emPreparo), "Pedido em preparo não foi excluído");
    }

    //testa a solicitação de exclusão de pedido de outro garçom, fora do Tempo de Confirmação, sem motivo e por quem não é garçom.
    @Test
    public void solicitarExclusaoInvalida(){
        Response response;
        Integer pedido;
        Integer emPreparo;
        Integer expirado;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        pedido = criarPedidoNoBanco(id(GARCOM), 33, null, "AGUARDANDO_CONFIRMACAO", 0);
        emPreparo = criarPedidoNoBanco(id(GARCOM), 34, null, "EM_PREPARO", 10);
        expirado = criarPedidoNoBanco(id(GARCOM), 35, null, "AGUARDANDO_CONFIRMACAO", 60);

        LOGGER.info("Tenta solicitar a exclusão do pedido de outro garçom e aguarda o erro");
        response = solicitar(token(OUTRO_GARCOM), pedido, "exclusao", "Mesa errada");
        assertEquals(403, response.statusCode(), "Garçom solicitou a exclusão de pedido de outro garçom");

        LOGGER.info("Tenta solicitar a exclusão de pedidos que já seguiram para a cozinha e aguarda o erro");
        response = solicitar(token(GARCOM), emPreparo, "exclusao", "Mesa errada");
        assertEquals(409, response.statusCode(), "Exclusão solicitada para pedido em preparo");
        assertTrue(response.jsonPath().getString("message").contains("já seguiu para a Cozinha"), "Recusa não informa o motivo");
        response = solicitar(token(GARCOM), expirado, "exclusao", "Mesa errada");
        assertEquals(409, response.statusCode(), "Exclusão solicitada após o fim do Tempo de Confirmação");

        LOGGER.info("Tenta solicitar sem motivo, com um chef e para pedido inexistente e aguarda o erro");
        assertEquals(400, solicitar(token(GARCOM), pedido, "exclusao", "").statusCode(), "Exclusão solicitada sem motivo");
        assertEquals(403, solicitar(token(CHEF), pedido, "exclusao", "Mesa errada").statusCode(), "Chef solicitou exclusão");
        assertEquals(404, solicitar(token(GARCOM), Integer.MAX_VALUE, "exclusao", "Mesa errada").statusCode(),
                "Exclusão solicitada para pedido inexistente");

        LOGGER.info("Garante que nenhuma solicitação foi gravada");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.solicitacao_edicao WHERE id_pedido IN (?, ?, ?)", pedido, emPreparo, expirado),
                "Solicitação inválida foi gravada");
    }

    //testa o gestor recusando uma solicitação pendente do garçom.
    @Test
    public void recusarSolicitacao(){
        Response response;
        Integer pedido;
        Integer solicitacao;

        LOGGER.info("Cria as entidades necessárias e uma solicitação de edição pendente");
        prepararEntidades();
        pedido = criarPedidoNoBanco(id(GARCOM), 36, null, "AGUARDANDO_CONFIRMACAO", 0);
        response = solicitar(token(GARCOM), pedido, "edicao", "Sem azeitona");
        assertEquals(201, response.statusCode(), "Não foi possível solicitar a edição do pedido");
        solicitacao = response.jsonPath().getInt("id");

        LOGGER.info("Valida que a solicitação aparece ao gestor com o tipo e o garçom");
        response = solicitacoesPendentes(token(GESTOR));
        assertEquals("EDICAO", response.jsonPath().getString("find { it.id == " + solicitacao + " }.tipo"), "Solicitação não aparece ao gestor");
        assertEquals("Sem azeitona", response.jsonPath().getString("find { it.id == " + solicitacao + " }.descricao"),
                "Solicitação não traz a descrição");

        LOGGER.info("Tenta consultar e recusar com o garçom e aguarda o erro");
        assertEquals(403, solicitacoesPendentes(token(GARCOM)).statusCode(), "Garçom consultou as solicitações pendentes");
        assertEquals(403, recusarSolicitacao(token(GARCOM), solicitacao).statusCode(), "Garçom recusou uma solicitação");

        LOGGER.info("Gestor recusa a solicitação e aguarda o sucesso");
        response = recusarSolicitacao(token(GESTOR), solicitacao);
        assertEquals(200, response.statusCode(), "Gestor não conseguiu recusar a solicitação");
        assertEquals("RECUSADA", response.jsonPath().getString("status"), "Solicitação não ficou recusada");
        assertEquals(id(GESTOR), ((Number) DbUtils.buscarValor("SELECT id_gestor FROM public.solicitacao_edicao WHERE id_solicitacao = ?"
                + " AND status = 'RECUSADA' AND respondida_em IS NOT NULL", solicitacao)).intValue(),
                "Recusa não registrou o gestor e a data");

        LOGGER.info("Valida que a solicitação saiu das pendentes e do aviso ao gestor e que o pedido não mudou");
        assertFalse(solicitacoesPendentes(token(GESTOR)).jsonPath().getList("id", Integer.class).contains(solicitacao),
                "Solicitação recusada continua pendente");
        assertNull(notificacoes(token(GESTOR)).jsonPath().get("find { it.tipo == 'SOLICITACAO_EDICAO' && it.idPedido == " + pedido + " }"),
                "Aviso da solicitação recusada continua pendente para o gestor");
        assertNull(valorDoPedido("id_ultimo_editor", pedido), "Recusa editou o pedido");

        LOGGER.info("Tenta recusar de novo e recusar uma solicitação inexistente e aguarda o erro");
        assertEquals(409, recusarSolicitacao(token(GESTOR), solicitacao).statusCode(), "Solicitação respondida foi recusada de novo");
        assertEquals(404, recusarSolicitacao(token(GESTOR), Integer.MAX_VALUE).statusCode(), "Solicitação inexistente foi recusada");
    }

    //testa o garçom pedindo a troca do prato e do nome do cliente e o gestor aceitando: a alteração é aplicada sozinha.
    @Test
    public void aceitarSolicitacaoAplicaTrocaDePratoENome(){
        Response response;
        Integer pedido;
        Integer item;
        Integer outroItem;
        Integer itemNovo;
        Integer solicitacao;
        BigDecimal arrozAntes;
        BigDecimal queijoAntes;

        LOGGER.info("Cria um pedido com 2 risotos e 1 salada aguardando confirmação e define o estoque");
        prepararEntidades();
        definirEstoque(idArroz, "10.000");
        definirEstoque(idQueijo, "1000.000");
        pedido = criarPedidoNoBanco(id(GARCOM), 38, "Ana", "AGUARDANDO_CONFIRMACAO", 0);
        item = criarItemNoBanco(pedido, idRisoto, 2, "80.00", null, "NA_FILA");
        outroItem = criarItemNoBanco(pedido, idSalada, 1, "25.00", null, "NA_FILA");
        arrozAntes = estoque(idArroz);
        queijoAntes = estoque(idQueijo);

        LOGGER.info("Tenta pedir a troca sem o novo prato, de item inexistente e pelo mesmo prato e aguarda o erro");
        assertEquals(400, solicitarAlteracao(token(GARCOM), pedido, item, null, null).statusCode(), "Troca sem o novo prato foi aceita");
        assertEquals(404, solicitarAlteracao(token(GARCOM), pedido, Integer.MAX_VALUE, idSalada, null).statusCode(),
                "Troca de item inexistente foi aceita");
        assertEquals(400, solicitarAlteracao(token(GARCOM), pedido, item, idRisoto, null).statusCode(), "Troca pelo mesmo prato foi aceita");

        LOGGER.info("Garçom pede para trocar o risoto pela salada e o nome do cliente para Bruno");
        response = solicitarAlteracao(token(GARCOM), pedido, item, idSalada, "Bruno");
        assertEquals(201, response.statusCode(), "Não foi possível solicitar a troca");
        solicitacao = response.jsonPath().getInt("id");
        assertEquals(nomeRisoto, response.jsonPath().getString("pratoAtual"), "Solicitação não traz o prato atual");
        assertEquals(nomeSalada, response.jsonPath().getString("pratoNovo"), "Solicitação não traz o novo prato");
        assertEquals("Ana", response.jsonPath().getString("nomeComandaAtual"), "Solicitação não traz o nome atual");
        assertEquals("Bruno", response.jsonPath().getString("nomeComandaNova"), "Solicitação não traz o novo nome");

        LOGGER.info("Tenta aceitar com o garçom e aguarda o erro");
        assertEquals(403, aceitarSolicitacao(token(GARCOM), solicitacao).statusCode(), "Garçom aceitou uma solicitação");

        LOGGER.info("Gestor aceita e a troca é aplicada no pedido e no estoque, e o garçom é avisado");
        response = aceitarSolicitacao(token(GESTOR), solicitacao);
        assertEquals(200, response.statusCode(), "Gestor não conseguiu aceitar a solicitação");
        assertEquals("ACEITA", response.jsonPath().getString("status"), "Solicitação não ficou aceita");
        assertEquals("Bruno", valorDoPedido("nome_comanda", pedido), "Nome do cliente não foi trocado");
        assertNull(valorDoItem("id_item", item), "Item com o prato antigo continua no pedido");
        assertNotNull(valorDoItem("id_item", outroItem), "O outro item do pedido foi removido");
        assertEquals(0, contar("SELECT COUNT(*) FROM public.item_pedido WHERE id_pedido = ? AND id_prato = ?", pedido, idRisoto),
                "Pedido ainda tem risoto");
        assertEquals(3, contar("SELECT COALESCE(SUM(quantidade), 0) FROM public.item_pedido WHERE id_pedido = ? AND id_prato = ?",
                pedido, idSalada), "Novo item não manteve a quantidade do item trocado");
        assertMesmoValor(arrozAntes.add(new BigDecimal("0.400")).toPlainString(), estoque(idArroz),
                "Estoque não recebeu de volta o arroz dos risotos");
        assertMesmoValor(queijoAntes.subtract(new BigDecimal("100")).toPlainString(), estoque(idQueijo),
                "Estoque não descontou a diferença de queijo");
        assertNotNull(notificacoes(token(GARCOM)).jsonPath().get("find { it.tipo == 'PEDIDO_EDITADO' && it.idPedido == " + pedido + " }"),
                "Garçom não foi avisado da edição");
        assertNull(notificacoes(token(GESTOR)).jsonPath().get("find { it.tipo == 'SOLICITACAO_EDICAO' && it.idPedido == " + pedido + " }"),
                "Aviso da solicitação aceita continua pendente para o gestor");

        LOGGER.info("Tenta aceitar de novo e aceitar uma solicitação inexistente e aguarda o erro");
        assertEquals(409, aceitarSolicitacao(token(GESTOR), solicitacao).statusCode(), "Solicitação respondida foi aceita de novo");
        assertEquals(404, aceitarSolicitacao(token(GESTOR), Integer.MAX_VALUE).statusCode(), "Solicitação inexistente foi aceita");

        LOGGER.info("Solicitação só com texto e de exclusão não são aplicadas pelo aceite");
        response = solicitar(token(GARCOM), pedido, "edicao", "Sem cebola");
        assertEquals(409, aceitarSolicitacao(token(GESTOR), response.jsonPath().getInt("id")).statusCode(),
                "Solicitação sem alteração estruturada foi aceita pelo aceite");
        response = solicitar(token(GARCOM), pedido, "exclusao", "Cliente desistiu");
        assertEquals(400, aceitarSolicitacao(token(GESTOR), response.jsonPath().getInt("id")).statusCode(),
                "Solicitação de exclusão foi aceita pelo aceite");

        LOGGER.info("Gestor também troca o nome do cliente ao editar o pedido");
        itemNovo = ((Number) DbUtils.buscarValor("SELECT id_item FROM public.item_pedido WHERE id_pedido = ? AND id_item <> ?",
                pedido, outroItem)).intValue();
        Map<String, Object> mantido = new HashMap<>(Map.of("id", outroItem, "quantidade", 1));
        Map<String, Object> novo = new HashMap<>(Map.of("id", itemNovo, "quantidade", 2));
        response = como(token(GESTOR)).body(Map.of("itens", List.of(mantido, novo), "nomeComanda", "Carlos"))
                .when().put(caminho + "/" + pedido).then().extract().response();
        assertEquals(200, response.statusCode(), "Gestor não conseguiu editar o nome do cliente");
        assertEquals("Carlos", valorDoPedido("nome_comanda", pedido), "Edição não trocou o nome do cliente");
    }

    //testa o gestor alocando e realocando o item ao chef, com o chef atual sendo o único que pode atualizar o item.
    @Test
    public void alocarItemAoChef(){
        Response response;
        Integer pedido;
        Integer item;
        Integer pronto;

        LOGGER.info("Cria as entidades necessárias e um pedido em preparo com um item na fila e outro pronto");
        prepararEntidades();
        pedido = criarPedidoNoBanco(id(GARCOM), 37, null, "EM_PREPARO", 5);
        item = criarItemNoBanco(pedido, idRisoto, 1, "40.00", null, "NA_FILA");
        pronto = criarItemNoBanco(pedido, idSalada, 1, "25.00", id(CHEF), "PRONTO");

        LOGGER.info("Gestor consulta os chefs de cozinha disponíveis");
        response = como(token(GESTOR)).when().get(caminho + "/chefs").then().extract().response();
        assertEquals(200, response.statusCode(), "Gestor não conseguiu consultar os chefs");
        assertTrue(response.jsonPath().getList("id", Integer.class).containsAll(List.of(id(CHEF), id(OUTRO_CHEF))), "Chefs não foram listados");
        assertFalse(response.jsonPath().getList("id", Integer.class).contains(id(GARCOM)), "Garçom apareceu na lista de chefs");

        LOGGER.info("Gestor aloca o item ao chef e o nome aparece no kanban");
        response = alocarChef(token(GESTOR), item, id(CHEF));
        assertEquals(200, response.statusCode(), "Gestor não conseguiu alocar o item: " + response.asString());
        assertEquals("Usuario Fluxo Chef", response.jsonPath().getString("chef"), "Chef do item divergente");
        assertEquals(id(CHEF), ((Number) valorDoItem("id_chef", item)).intValue(), "Alocação não foi gravada");
        response = kanban(token(CHEF));
        assertEquals("Usuario Fluxo Chef", response.jsonPath().getString("find { it.status == 'EM_PREPARO' }.pedidos.find { it.id == "
                + pedido + " }.itens.find { it.id == " + item + " }.chef"), "Chef do item não aparece no kanban");

        LOGGER.info("Gestor realoca o item ao outro chef, que passa a ser o único responsável");
        response = alocarChef(token(GESTOR), item, id(OUTRO_CHEF));
        assertEquals(200, response.statusCode(), "Gestor não conseguiu realocar o item");
        assertEquals(id(OUTRO_CHEF), ((Number) valorDoItem("id_chef", item)).intValue(), "Realocação não foi gravada");
        assertEquals(403, atualizarStatus(token(CHEF), item, "EM_PREPARO").statusCode(), "Chef anterior continuou alterando o item");
        assertEquals(200, atualizarStatus(token(OUTRO_CHEF), item, "EM_PREPARO").statusCode(), "Novo chef não conseguiu alterar o item");

        LOGGER.info("Gestor ainda pode realocar o item em preparo, mas não o item pronto");
        assertEquals(200, alocarChef(token(GESTOR), item, id(CHEF)).statusCode(), "Item em preparo não pôde ser realocado");
        response = alocarChef(token(GESTOR), pronto, id(OUTRO_CHEF));
        assertEquals(409, response.statusCode(), "Item pronto foi realocado");
        assertEquals(id(CHEF), ((Number) valorDoItem("id_chef", pronto)).intValue(), "Chef do item pronto mudou");
    }

    //testa a alocação com pedido aguardando confirmação, usuário que não é chef, dados inválidos e perfis sem permissão.
    @Test
    public void alocarItemAoChefInvalido(){
        Response response;
        Integer aguardando;
        Integer itemAguardando;
        Integer emPreparo;
        Integer item;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        aguardando = criarPedidoNoBanco(id(GARCOM), 38, null, "AGUARDANDO_CONFIRMACAO", 0);
        itemAguardando = criarItemNoBanco(aguardando, idRisoto, 1, "40.00", null, "NA_FILA");
        emPreparo = criarPedidoNoBanco(id(GARCOM), 39, null, "EM_PREPARO", 5);
        item = criarItemNoBanco(emPreparo, idRisoto, 1, "40.00", null, "NA_FILA");

        LOGGER.info("Tenta alocar item de pedido que ainda não seguiu para a cozinha e aguarda o erro");
        response = alocarChef(token(GESTOR), itemAguardando, id(CHEF));
        assertEquals(409, response.statusCode(), "Item de pedido aguardando confirmação foi alocado");

        LOGGER.info("Tenta alocar a um garçom, a um chef inexistente e sem chef e aguarda o erro");
        assertEquals(400, alocarChef(token(GESTOR), item, id(GARCOM)).statusCode(), "Item foi alocado a um garçom");
        assertEquals(404, alocarChef(token(GESTOR), item, Integer.MAX_VALUE).statusCode(), "Item foi alocado a chef inexistente");
        assertEquals(400, alocarChef(token(GESTOR), item, null).statusCode(), "Item foi alocado sem informar o chef");

        LOGGER.info("Tenta alocar item inexistente e com perfis sem permissão e aguarda o erro");
        assertEquals(404, alocarChef(token(GESTOR), Integer.MAX_VALUE, id(CHEF)).statusCode(), "Item inexistente foi alocado");
        assertEquals(403, alocarChef(token(CHEF), item, id(CHEF)).statusCode(), "Chef alocou um item");
        assertEquals(401, alocarChef("", item, id(CHEF)).statusCode(), "Item alocado sem autenticação");
        assertEquals(403, como(token(GARCOM)).when().get(caminho + "/chefs").then().extract().response().statusCode(),
                "Garçom consultou os chefs");

        LOGGER.info("Garante que nenhum item foi alocado");
        assertNull(valorDoItem("id_chef", item), "Tentativa inválida alocou o item");
        assertNull(valorDoItem("id_chef", itemAguardando), "Item de pedido aguardando confirmação ficou com chef");
    }

    //testa o garçom registrando a entrega do pedido pronto, que passa a aparecer ao caixa.
    @Test
    public void registrarEntregaDoPedido(){
        Response response;
        Integer pronto;
        Integer emPreparo;

        LOGGER.info("Cria as entidades necessárias, um pedido pronto e um em preparo");
        prepararEntidades();
        pronto = criarPedidoNoBanco(id(GARCOM), 40, null, "PRONTO", 20);
        criarItemNoBanco(pronto, idRisoto, 2, "80.00", id(CHEF), "PRONTO");
        emPreparo = criarPedidoNoBanco(id(GARCOM), 41, null, "EM_PREPARO", 10);

        LOGGER.info("Tenta registrar a entrega com o caixa e sem token e aguarda o erro");
        assertEquals(403, registrarEntrega(token(CAIXA), pronto).statusCode(), "Caixa registrou a entrega");
        assertEquals(401, registrarEntrega("", pronto).statusCode(), "Entrega registrada sem autenticação");

        LOGGER.info("Garçom registra a entrega do pedido pronto");
        response = registrarEntrega(token(GARCOM), pronto);
        assertEquals(200, response.statusCode(), "Garçom não conseguiu registrar a entrega: " + response.asString());
        assertEquals("ENTREGUE", response.jsonPath().getString("status"), "Pedido não ficou entregue");
        assertEquals("ENTREGUE", valorDoPedido("status", pronto), "Entrega não foi gravada");
        assertNotNull(valorDoPedido("entregue_em", pronto), "Data da entrega não foi registrada");
        assertEquals(1, contarHistorico(pronto, "ENTREGUE"), "Entrega não entrou no histórico");

        LOGGER.info("Valida que o pedido entregue aparece ao caixa");
        response = entregues(token(CAIXA), "/entregues", Map.of());
        assertTrue(response.jsonPath().getList("id", Integer.class).contains(pronto), "Pedido entregue não apareceu ao caixa");

        LOGGER.info("Tenta entregar de novo, entregar pedido em preparo e pedido inexistente e aguarda o erro");
        assertEquals(409, registrarEntrega(token(GARCOM), pronto).statusCode(), "Pedido foi entregue duas vezes");
        assertEquals(409, registrarEntrega(token(GARCOM), emPreparo).statusCode(), "Pedido em preparo foi entregue");
        assertEquals("EM_PREPARO", valorDoPedido("status", emPreparo), "Pedido em preparo mudou de status");
        assertEquals(404, registrarEntrega(token(GARCOM), Integer.MAX_VALUE).statusCode(), "Pedido inexistente foi entregue");
    }

    //testa o caixa filtrando os pedidos entregues pela mesa e pela comanda e somando os valores totais.
    @Test
    public void filtrarPedidosEntregues(){
        Response response;
        Integer mesa;
        Integer mesaOutroGarcom;
        Integer comanda;
        Integer emPreparo;
        List<Integer> encontrados;

        LOGGER.info("Cria as entidades necessárias, dois pedidos entregues da mesa 9040, um da comanda e um em preparo");
        prepararEntidades();
        mesa = criarPedidoNoBanco(id(GARCOM), 9040, null, "ENTREGUE", 30);
        criarItemNoBanco(mesa, idRisoto, 2, "80.00", id(CHEF), "PRONTO");
        mesaOutroGarcom = criarPedidoNoBanco(id(OUTRO_GARCOM), 9040, null, "ENTREGUE", 20);
        criarItemNoBanco(mesaOutroGarcom, idSalada, 1, "25.00", id(CHEF), "PRONTO");
        comanda = criarPedidoNoBanco(id(GARCOM), null, "Comanda Fluxo Joao Silva", "ENTREGUE", 25);
        criarItemNoBanco(comanda, idSalada, 2, "50.00", id(CHEF), "PRONTO");
        emPreparo = criarPedidoNoBanco(id(GARCOM), 9040, null, "EM_PREPARO", 5);

        LOGGER.info("Filtra pela mesa e valida que só os pedidos entregues da mesa aparecem");
        response = entregues(token(CAIXA), "/entregues", Map.of("mesa", 9040));
        assertEquals(200, response.statusCode(), "Caixa não conseguiu filtrar pela mesa");
        encontrados = response.jsonPath().getList("id", Integer.class);
        assertTrue(encontrados.containsAll(List.of(mesa, mesaOutroGarcom)), "Pedidos entregues da mesa não apareceram");
        assertFalse(encontrados.contains(comanda), "Pedido de outra mesa apareceu no filtro");
        assertFalse(encontrados.contains(emPreparo), "Pedido que não foi entregue apareceu no filtro");

        LOGGER.info("Valida a quantidade e a soma dos valores totais da mesa");
        response = entregues(token(CAIXA), "/entregues/total", Map.of("mesa", 9040));
        assertEquals(200, response.statusCode(), "Caixa não conseguiu consultar o total da mesa");
        assertEquals(2, response.jsonPath().getInt("quantidadePedidos"), "Quantidade de pedidos da mesa divergente");
        assertMesmoValor("105.00", response.jsonPath().getString("valorTotal"), "Soma dos valores da mesa divergente");

        LOGGER.info("Filtra por um trecho da comanda, sem diferenciar maiúsculas");
        response = entregues(token(CAIXA), "/entregues", Map.of("comanda", "fluxo joao"));
        encontrados = response.jsonPath().getList("id", Integer.class);
        assertTrue(encontrados.contains(comanda), "Pedido da comanda não apareceu no filtro");
        assertFalse(encontrados.contains(mesa), "Pedido de mesa apareceu no filtro por comanda");
        response = entregues(token(CAIXA), "/entregues/total", Map.of("comanda", "fluxo joao"));
        assertEquals(1, response.jsonPath().getInt("quantidadePedidos"), "Quantidade de pedidos da comanda divergente");
        assertMesmoValor("50.00", response.jsonPath().getString("valorTotal"), "Soma dos valores da comanda divergente");

        LOGGER.info("Sem filtro, todos os pedidos entregues aparecem");
        encontrados = entregues(token(CAIXA), "/entregues", Map.of()).jsonPath().getList("id", Integer.class);
        assertTrue(encontrados.containsAll(List.of(mesa, mesaOutroGarcom, comanda)), "Lista sem filtro não trouxe todos os entregues");

        LOGGER.info("Tenta filtrar com mesa inválida e consultar o total com o garçom e aguarda o erro");
        assertEquals(400, entregues(token(CAIXA), "/entregues", Map.of("mesa", "abc")).statusCode(), "Filtro aceitou mesa inválida");
        assertEquals(403, entregues(token(GARCOM), "/entregues/total", Map.of()).statusCode(), "Garçom consultou o total dos entregues");
        assertEquals(401, entregues("", "/entregues/total", Map.of()).statusCode(), "Total consultado sem autenticação");
    }

    //testa o caminho completo do pedido, do cadastro ao pagamento.
    @Test
    public void fluxoCompletoDoPedido(){
        Response response;
        Integer pedido;
        Integer item;

        LOGGER.info("Cria as entidades necessárias e o garçom cadastra um pedido de um risoto");
        prepararEntidades();
        response = cadastrarPedidoDoGarcom(9050, List.of(item(idRisoto, 1, null)));
        pedido = response.jsonPath().getInt("id");
        item = response.jsonPath().getInt("itens[0].id");

        LOGGER.info("Antecipa o registro em 3 minutos e aguarda a confirmação automática levar o pedido à cozinha");
        DbUtils.executar("UPDATE public.pedido SET criado_em = criado_em - INTERVAL '3 minutes' WHERE id_pedido = ?", pedido);
        assertTrue(esperarStatus(pedido, "EM_PREPARO"), "Pedido não seguiu para a cozinha ao fim do Tempo de Confirmação");

        LOGGER.info("Gestor aloca o item ao chef, que prepara e termina o item");
        assertEquals(200, alocarChef(token(GESTOR), item, id(CHEF)).statusCode(), "Gestor não conseguiu alocar o item");
        assertEquals(200, atualizarStatus(token(CHEF), item, "EM_PREPARO").statusCode(), "Chef não conseguiu iniciar o preparo");
        response = atualizarStatus(token(CHEF), item, "PRONTO");
        assertEquals("PRONTO", response.jsonPath().getString("statusPedido"), "Pedido não ficou pronto");

        LOGGER.info("Garçom recebe o aviso e registra a entrega");
        assertNotNull(notificacoes(token(GARCOM)).jsonPath().get("find { it.tipo == 'PEDIDO_PRONTO' && it.idPedido == " + pedido + " }"),
                "Garçom não foi avisado do pedido pronto");
        assertEquals(200, registrarEntrega(token(GARCOM), pedido).statusCode(), "Garçom não conseguiu registrar a entrega");

        LOGGER.info("Caixa encontra o pedido pela mesa, confere o total e registra o pagamento");
        response = entregues(token(CAIXA), "/entregues", Map.of("mesa", 9050));
        assertTrue(response.jsonPath().getList("id", Integer.class).contains(pedido), "Caixa não encontrou o pedido pela mesa");
        assertMesmoValor("40.00", entregues(token(CAIXA), "/entregues/total", Map.of("mesa", 9050)).jsonPath().getString("valorTotal"),
                "Total da mesa divergente");
        response = como(token(CAIXA)).when().post(caminho + "/" + pedido + "/pagamento").then().extract().response();
        assertEquals(201, response.statusCode(), "Caixa não conseguiu registrar o pagamento");
        assertEquals("ENCERRADO", response.jsonPath().getString("statusPedido"), "Pedido não foi encerrado");

        LOGGER.info("Valida que todas as etapas do pedido ficaram no histórico");
        for (String status : List.of("AGUARDANDO_CONFIRMACAO", "EM_PREPARO", "PRONTO", "ENTREGUE", "ENCERRADO")) {
            assertEquals(1, contarHistorico(pedido, status), "Etapa " + status + " não entrou no histórico");
        }

        LOGGER.info("Tenta editar e excluir o pedido encerrado e aguarda o erro");
        assertEquals(409, editarPedido(token(GESTOR), pedido, List.of(itemExistente(item, 1, null))).statusCode(),
                "Pedido encerrado foi editado");
        assertEquals(409, excluirPedido(token(GESTOR), pedido).statusCode(), "Pedido encerrado foi excluído");
    }

    //testa 30 garçons usando o sistema ao mesmo tempo.
    @Test
    public void atenderTrintaUsuariosSimultaneos() throws Exception {
        List<CompletableFuture<HttpResponse<String>>> logins = new ArrayList<>();
        List<CompletableFuture<HttpResponse<String>>> pedidos = new ArrayList<>();
        List<CompletableFuture<HttpResponse<String>>> consultas = new ArrayList<>();
        List<String> sessoes = new ArrayList<>();
        HttpClient cliente;
        String corpo;

        LOGGER.info("Cria as entidades necessárias, estoque para 30 risotos e 30 garçons");
        prepararEntidades();
        definirEstoque(idArroz, "100");
        definirEstoque(idQueijo, "5000");
        for (int i = 1; i <= totalUsuariosSimultaneos; i++) {
            cadastrarUsuario("GARCOM", cpfValido(String.format("852%06d", i)), "Usuario Carga " + i, prefixoCarga + i,
                    prefixoCarga + i + "@fluxo.inovatech.com");
        }
        cliente = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

        LOGGER.info("Os 30 garçons entram no sistema ao mesmo tempo");
        for (int i = 1; i <= totalUsuariosSimultaneos; i++) {
            corpo = "{\"nomeUsuario\":\"" + prefixoCarga + i + "\",\"senha\":\"" + senha + "\"}";
            logins.add(cliente.sendAsync(requisicao("/usuario/login", null).POST(HttpRequest.BodyPublishers.ofString(corpo)).build(),
                    HttpResponse.BodyHandlers.ofString()));
        }
        assertEquals(Collections.nCopies(totalUsuariosSimultaneos, 200), statusDasRespostas(logins), "Nem todos os garçons conseguiram entrar");
        for (CompletableFuture<HttpResponse<String>> login : logins) {
            sessoes.add(JsonPath.from(login.get().body()).getString("token"));
        }

        LOGGER.info("Cada garçom cadastra um pedido e consulta o kanban, todos ao mesmo tempo");
        for (int i = 0; i < totalUsuariosSimultaneos; i++) {
            corpo = "{\"numeroMesa\":" + (9100 + i) + ",\"itens\":[{\"idPrato\":" + idRisoto + ",\"quantidade\":1}]}";
            pedidos.add(cliente.sendAsync(requisicao(caminho, sessoes.get(i)).POST(HttpRequest.BodyPublishers.ofString(corpo)).build(),
                    HttpResponse.BodyHandlers.ofString()));
            consultas.add(cliente.sendAsync(requisicao(caminho + "/kanban", sessoes.get(i)).GET().build(),
                    HttpResponse.BodyHandlers.ofString()));
        }
        assertEquals(Collections.nCopies(totalUsuariosSimultaneos, 201), statusDasRespostas(pedidos),
                "Nem todos os pedidos simultâneos foram aceitos");
        assertEquals(Collections.nCopies(totalUsuariosSimultaneos, 200), statusDasRespostas(consultas),
                "Nem todas as consultas simultâneas ao kanban foram atendidas");

        LOGGER.info("Valida que cada pedido foi registrado e descontado do estoque uma única vez");
        assertEquals(totalUsuariosSimultaneos, contar("SELECT COUNT(*) FROM public.pedido WHERE id_garcom IN"
                + " (SELECT id_usuario FROM public.usuario WHERE login_usuario LIKE ?)", prefixoCarga + "%"), "Quantidade de pedidos divergente");
        assertMesmoValor("94.000", estoque(idArroz), "Arroz não foi descontado uma vez por pedido");
        assertMesmoValor("3500", estoque(idQueijo), "Queijo não foi descontado uma vez por pedido");
    }
}
