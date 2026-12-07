package br.ufla.inovatech.service.cases;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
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
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

public class PedidoAPICasoTeste extends BaseTeste {

    private static final Logger LOGGER = Logger.getLogger(PedidoAPICasoTeste.class.getName());
    private static final String caminho = "/pedido";
    private static final String nomePrato = "Prato Teste Pedido";
    private static final String nomeOutroPrato = "Prato Teste Estatistica";
    private static final String[][] usuarios = {
            {"GARCOM", "12345678062", "garcom"},
            {"GARCOM", "23456789173", "outrogarcom"},
            {"CHEF_COZINHA", "34567891228", "chef"},
            {"CHEF_COZINHA", "45678912364", "outrochef"},
            {"GESTOR_PEDIDOS", "56789123482", "gestor"},
            {"CAIXA", "67891234582", "caixa"}
    };

    private final List<Integer> pedidosCriados = new ArrayList<>();
    private final List<String> tokens = new ArrayList<>();
    private final List<Integer> ids = new ArrayList<>();
    private Integer idPrato;
    private HttpClient clienteEventos;

    //cria o prato e um usuário de cada perfil usado nos testes de pedido.
    private void prepararEntidades(){
        for(String[] u : usuarios){
            removerUsuario(u[1], u[2]);
        }
        DbUtils.executar("DELETE FROM public.prato WHERE nome = ?", nomePrato);
        Object prato = DbUtils.buscarValor("INSERT INTO public.prato (nome, preco) VALUES (?, 39.90) RETURNING id_prato", nomePrato);
        assertNotNull(prato, "Não foi possível criar o prato necessário para o teste");
        idPrato = ((Number) prato).intValue();

        for(String[] u : usuarios){
            criarUsuario(u[0], u[1], u[2]);
        }
    }

    //cadastra um usuário pela API com o perfil informado e guarda o token e o id dele.
    private void criarUsuario(String perfil, String cpf, String apelido){
        Map<String, String> corpo = Map.of(
                "nome", "Usuario Teste " + Character.toUpperCase(apelido.charAt(0)) + apelido.substring(1),
                "nomeUsuario", "teste" + apelido,
                "email", apelido + "@pedido.inovatech.com",
                "senha", "Teste@123",
                "cpf", cpf,
                "perfil", perfil);
        Response response = given().contentType("application/json").body(corpo)
                .when().post("/usuario/cadastro").then().extract().response();
        assertEquals(200, response.statusCode(), "Não foi possível criar o usuário " + apelido + " necessário para o teste");

        Object id = DbUtils.buscarValor("SELECT id_usuario FROM public.usuario WHERE cpf = ?", cpf);
        assertNotNull(id, "Usuário cadastrado não encontrado no banco");
        tokens.add(response.jsonPath().getString("token"));
        ids.add(((Number) id).intValue());
    }

    //remove o usuário de execuções anteriores junto com os pedidos registrados por ele.
    private void removerUsuario(String cpf, String apelido){
        String filtro = "(SELECT id_usuario FROM public.usuario WHERE cpf = ? OR login_usuario = ? OR email = ?)";
        String login = "teste" + apelido;
        String email = apelido + "@pedido.inovatech.com";
        DbUtils.executar("DELETE FROM public.pagamento WHERE id_caixa IN " + filtro
                + " OR id_pedido IN (SELECT id_pedido FROM public.pedido WHERE id_garcom IN " + filtro + ")",
                cpf, login, email, cpf, login, email);
        DbUtils.executar("DELETE FROM public.pedido WHERE id_garcom IN " + filtro, cpf, login, email);
        DbUtils.executar("UPDATE public.pedido SET id_ultimo_editor = NULL WHERE id_ultimo_editor IN " + filtro,
            cpf, login, email);
        DbUtils.executar("UPDATE public.pedido SET id_gestor_responsavel = NULL WHERE id_gestor_responsavel IN " + filtro,
            cpf, login, email);
        DbUtils.executar("UPDATE public.item_pedido SET id_chef = NULL WHERE id_chef IN " + filtro, cpf, login, email);
        DbUtils.executar("DELETE FROM public.usuario WHERE cpf = ? OR login_usuario = ? OR email = ?", cpf, login, email);
    }

    //retorna o token do usuário criado na posição informada da lista de usuários.
    private String token(int posicao){
        return tokens.get(posicao);
    }

    //retorna o id do usuário criado na posição informada da lista de usuários.
    private Integer id(int posicao){
        return ids.get(posicao);
    }

    //remove os pedidos, os usuários e o prato criados no teste e fecha a conexão de eventos.
    @Override
    @AfterEach
    public void TearDown(){
        if (clienteEventos != null) {
            clienteEventos.shutdownNow();
            clienteEventos = null;
        }
        for(Integer id : pedidosCriados){
            DbUtils.executar("DELETE FROM public.pagamento WHERE id_pedido = ?", id);
            DbUtils.executar("DELETE FROM public.pedido WHERE id_pedido = ?", id);
        }
        for(String[] u : usuarios){
            removerUsuario(u[1], u[2]);
        }
        if (idPrato != null) {
            DbUtils.executar("DELETE FROM public.prato WHERE id_prato = ?", idPrato);
        }
        DbUtils.executar("DELETE FROM public.prato WHERE nome = ?", nomeOutroPrato);
        pedidosCriados.clear();
        tokens.clear();
        ids.clear();
        idPrato = null;
        super.TearDown();
    }

    //cria um pedido direto no banco, pois o cadastro de pedidos ainda não existe na API.
    private Integer criarPedido(Integer idGarcom, Integer mesa, String status, int minutosAtras){
        Object id = DbUtils.buscarValor("INSERT INTO public.pedido (id_garcom, numero_mesa, status, criado_em,"
                + " confirmado_em, entregue_em, encerrado_em) VALUES (?, ?, ?, NOW() - make_interval(mins => ?),"
                + " CASE WHEN ? <> 'AGUARDANDO_CONFIRMACAO' THEN NOW() END,"
                + " CASE WHEN ? IN ('ENTREGUE', 'ENCERRADO') THEN NOW() END,"
                + " CASE WHEN ? = 'ENCERRADO' THEN NOW() END) RETURNING id_pedido",
                idGarcom, mesa, status, minutosAtras, status, status, status);
        assertNotNull(id, "Não foi possível criar o pedido necessário para o teste");
        pedidosCriados.add(((Number) id).intValue());
        return ((Number) id).intValue();
    }

    //cria um item do pedido direto no banco com o chef e o status informados.
    private Integer criarItem(Integer idPedido, int quantidade, String valor, Integer idChef, String status){
        Object id = DbUtils.buscarValor("INSERT INTO public.item_pedido (id_pedido, id_prato, quantidade, valor_pedido,"
                + " id_chef, status) VALUES (?, ?, ?, ?, ?, ?) RETURNING id_item",
                idPedido, idPrato, quantidade, new BigDecimal(valor), idChef, status);
        assertNotNull(id, "Não foi possível criar o item do pedido necessário para o teste");
        return ((Number) id).intValue();
    }

    //cria direto no banco um pedido na data informada, entregue depois dos minutos de espera.
    private Integer criarPedidoNaData(Integer idGarcom, Integer mesa, String status, LocalDateTime criadoEm, int minutosEspera){
        LocalDateTime entregueEm = criadoEm.plusMinutes(minutosEspera);
        LocalDateTime encerradoEm = "ENCERRADO".equals(status) ? entregueEm : null;
        Object id = DbUtils.buscarValor("INSERT INTO public.pedido (id_garcom, numero_mesa, status, criado_em, confirmado_em,"
                + " entregue_em, encerrado_em) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id_pedido",
                idGarcom, mesa, status, criadoEm, criadoEm, entregueEm, encerradoEm);
        assertNotNull(id, "Não foi possível criar o pedido necessário para o teste");
        pedidosCriados.add(((Number) id).intValue());
        return ((Number) id).intValue();
    }

    //cria direto no banco um item pronto do prato informado.
    private Integer criarItemDoPrato(Integer idPedido, Integer prato, int quantidade, String valor){
        Object id = DbUtils.buscarValor("INSERT INTO public.item_pedido (id_pedido, id_prato, quantidade, valor_pedido, status)"
                + " VALUES (?, ?, ?, ?, 'PRONTO') RETURNING id_item", idPedido, prato, quantidade, new BigDecimal(valor));
        assertNotNull(id, "Não foi possível criar o item do pedido necessário para o teste");
        return ((Number) id).intValue();
    }

    //envia a confirmação de pagamento do pedido usando o token informado.
    private Response registrarPagamento(String token, Integer idPedido){
        return como(token).when().post(caminho + "/" + idPedido + "/pagamento").then().extract().response();
    }

    //conta os pagamentos registrados para o pedido informado.
    private int contarPagamentos(Integer idPedido){
        return ((Number) DbUtils.buscarValor("SELECT COUNT(*) FROM public.pagamento WHERE id_pedido = ?", idPedido)).intValue();
    }

    //busca direto no banco um valor do pedido informado.
    private Object valorDoPedido(String coluna, Integer idPedido){
        return DbUtils.buscarValor("SELECT " + coluna + " FROM public.pedido WHERE id_pedido = ?", idPedido);
    }

    //conta no histórico as mudanças registradas para o pedido e o item informados.
    private int contarHistorico(Integer idPedido, Integer idItem, String status){
        Object total = idItem == null
                ? DbUtils.buscarValor("SELECT COUNT(*) FROM public.historico_status WHERE id_pedido = ?"
                        + " AND id_item IS NULL AND status = ? AND alterado_em IS NOT NULL", idPedido, status)
                : DbUtils.buscarValor("SELECT COUNT(*) FROM public.historico_status WHERE id_pedido = ?"
                        + " AND id_item = ? AND status = ? AND alterado_em IS NOT NULL", idPedido, idItem, status);
        return ((Number) total).intValue();
    }

    //monta uma requisição usando o token informado no lugar do token do administrador.
    private RequestSpecification como(String token){
        return given().config(RestAssured.config()
                        .headerConfig(HeaderConfig.headerConfig().overwriteHeadersWithName("Authorization")))
                .header("Authorization", "Bearer " + token)
                .contentType("application/json");
    }

    //envia a solicitação de edição de um pedido com o token informado.
    private Response solicitarEdicao(String token, Integer idPedido, String descricao){
        return como(token).body(Map.of("descricao", descricao))
                .when().post(caminho + "/" + idPedido + "/solicitacao-edicao")
                .then().extract().response();
    }

    //envia a atualização de status de um item do pedido com o token informado.
    private Response atualizarStatus(String token, Integer idItem, String status){
        return como(token).body(Map.of("status", status))
                .when().put(caminho + "/item/" + idItem + "/status")
                .then().extract().response();
    }

    //consulta as notificações pendentes do usuário dono do token.
    private Response notificacoes(String token){
        return como(token).when().get("/notificacao").then().extract().response();
    }

    //abre a conexão de eventos com o token informado e guarda o nome de cada evento recebido.
    private List<String> ouvirEventos(String token){
        List<String> eventos = new CopyOnWriteArrayList<>();
        clienteEventos = HttpClient.newHttpClient();
        HttpRequest requisicao = HttpRequest.newBuilder(URI.create(RestAssured.baseURI + "/evento"))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "text/event-stream")
                .GET()
                .build();
        clienteEventos.sendAsync(requisicao, HttpResponse.BodyHandlers.ofLines())
                .thenAccept(resposta -> resposta.body()
                        .filter(linha -> linha.startsWith("event:"))
                        .forEach(linha -> eventos.add(linha.substring(6).trim())));
        return eventos;
    }

    //espera até 5 segundos pela chegada do evento informado.
    private boolean esperarEvento(List<String> eventos, String nome){
        long limite = System.currentTimeMillis() + 5000;
        while (System.currentTimeMillis() < limite) {
            if (eventos.contains(nome)) {
                return true;
            }
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return eventos.contains(nome);
    }

    //testa as colunas do kanban, a ordem pelo tempo de espera e a ausência dos pedidos encerrados.
    @Test
    public void kanbanColunasEOrdenacao(){
        Response response;
        Integer aguardando;
        Integer maisAntigo;
        Integer maisNovo;
        Integer encerrado;
        List<Integer> emPreparo;
        String cartao;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        aguardando = criarPedido(id(0),1,"AGUARDANDO_CONFIRMACAO",1);
        maisAntigo = criarPedido(id(0),2,"EM_PREPARO",20);
        maisNovo = criarPedido(id(1),3,"EM_PREPARO",10);
        encerrado = criarPedido(id(0),4,"ENCERRADO",30);
        criarItem(maisAntigo,2,"79.80",id(2),"EM_PREPARO");
        criarItem(maisAntigo,1,"39.90",null,"NA_FILA");

        LOGGER.info("Consulta o kanban com um chef de cozinha e valida as colunas por status");
        response = como(token(2)).when().get(caminho + "/kanban").then().extract().response();
        assertEquals(200,response.statusCode(),"Chef de cozinha não conseguiu visualizar o kanban");
        assertEquals(List.of("AGUARDANDO_CONFIRMACAO","EM_PREPARO","PRONTO","ENTREGUE","ENCERRADO"),response.jsonPath().getList("status"),
                "Colunas do kanban divergentes");

        LOGGER.info("Valida que pedidos encerrados aparecem na coluna encerrada");
        assertTrue(response.jsonPath().getList("find { it.status == 'ENCERRADO' }.pedidos.id",Integer.class).contains(encerrado),
            "Pedido encerrado não apareceu na coluna encerrada");
        assertTrue(response.jsonPath().getList("find { it.status == 'AGUARDANDO_CONFIRMACAO' }.pedidos.id",Integer.class)
                .contains(aguardando),"Pedido aguardando confirmação não está na sua coluna");

        LOGGER.info("Valida que o pedido com maior tempo de espera aparece primeiro na coluna");
        emPreparo = response.jsonPath().getList("find { it.status == 'EM_PREPARO' }.pedidos.id",Integer.class);
        assertTrue(emPreparo.containsAll(List.of(maisAntigo,maisNovo)),"Pedidos em preparo não estão na sua coluna");
        assertTrue(emPreparo.indexOf(maisAntigo) < emPreparo.indexOf(maisNovo),"Pedido mais antigo não aparece primeiro");

        LOGGER.info("Valida a mesa, o garçom, o tempo de espera e o chef de cada item do pedido");
        cartao = "find { it.status == 'EM_PREPARO' }.pedidos.find { it.id == " + maisAntigo + " }";
        assertEquals(2,response.jsonPath().getInt(cartao + ".numeroMesa"),"Mesa do pedido divergente");
        assertEquals("Usuario Teste Garcom",response.jsonPath().getString(cartao + ".garcom"),"Garçom do pedido divergente");
        assertTrue(response.jsonPath().getLong(cartao + ".tempoEsperaSegundos") >= 20 * 60 - 5,"Tempo de espera divergente");
        assertEquals(2,response.jsonPath().getList(cartao + ".itens").size(),"Quantidade de itens do pedido divergente");
        assertTrue(response.jsonPath().getList(cartao + ".itens.chef").contains("Usuario Teste Chef"),
                "Chef de cozinha do item não foi exibido");
    }

    //testa o acesso às rotas de pedido, notificação e eventos sem token.
    @Test
    public void acessoSemAutenticacao(){
        Response response;

        LOGGER.info("Tenta consultar o kanban sem token e aguarda o erro");
        response = como("").when().get(caminho + "/kanban").then().extract().response();
        assertEquals(401,response.statusCode(),"Kanban consultado sem autenticação");

        LOGGER.info("Tenta consultar os pedidos entregues sem token e aguarda o erro");
        response = como("").when().get(caminho + "/entregues").then().extract().response();
        assertEquals(401,response.statusCode(),"Pedidos entregues consultados sem autenticação");

        LOGGER.info("Tenta consultar as notificações sem token e aguarda o erro");
        response = como("").when().get("/notificacao").then().extract().response();
        assertEquals(401,response.statusCode(),"Notificações consultadas sem autenticação");

        LOGGER.info("Tenta abrir a conexão de eventos sem token e aguarda o erro");
        response = como("").when().get("/evento").then().extract().response();
        assertEquals(401,response.statusCode(),"Conexão de eventos aberta sem autenticação");
    }

    //testa a consulta do caixa aos pedidos entregues com os preços e o valor total.
    @Test
    public void consultarPedidosEntregues(){
        Response response;
        Integer entregue;
        Integer emPreparo;
        String pedido;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        entregue = criarPedido(id(0),5,"ENTREGUE",40);
        criarItem(entregue,2,"79.80",id(2),"PRONTO");
        criarItem(entregue,1,"25.00",id(2),"PRONTO");
        emPreparo = criarPedido(id(0),6,"EM_PREPARO",5);

        LOGGER.info("Consulta os pedidos entregues com o caixa e valida que só eles aparecem");
        response = como(token(5)).when().get(caminho + "/entregues").then().extract().response();
        assertEquals(200,response.statusCode(),"Caixa não conseguiu consultar os pedidos entregues");
        assertTrue(response.jsonPath().getList("id",Integer.class).contains(entregue),"Pedido entregue não foi listado");
        assertFalse(response.jsonPath().getList("id",Integer.class).contains(emPreparo),"Pedido em preparo foi listado ao caixa");

        LOGGER.info("Valida a mesa, os preços dos itens e o valor total do pedido");
        pedido = "find { it.id == " + entregue + " }";
        assertEquals(5,response.jsonPath().getInt(pedido + ".numeroMesa"),"Mesa do pedido divergente");
        assertEquals(0,new BigDecimal("104.80").compareTo(new BigDecimal(response.jsonPath().getString(pedido + ".valorTotal"))),
                "Valor total do pedido divergente");
        assertEquals(0,new BigDecimal("39.90").compareTo(new BigDecimal(response.jsonPath().getString(pedido + ".itens[0].precoUnitario"))),
                "Preço unitário do item divergente");
        assertEquals(2,response.jsonPath().getInt(pedido + ".itens[0].quantidade"),"Quantidade do item divergente");

        LOGGER.info("Tenta consultar os pedidos entregues com um garçom e aguarda o erro");
        response = como(token(0)).when().get(caminho + "/entregues").then().extract().response();
        assertEquals(403,response.statusCode(),"Garçom consultou os pedidos aguardando pagamento");
    }

    //testa a solicitação de edição pelo garçom dono do pedido e o aviso ao gestor de pedidos.
    @Test
    public void solicitarEdicao(){
        Response response;
        Integer pedido;
        Integer emPreparo;
        Integer expirado;
        Object total;
        String notificacao;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        pedido = criarPedido(id(0),7,"AGUARDANDO_CONFIRMACAO",0);
        emPreparo = criarPedido(id(0),8,"EM_PREPARO",10);
        expirado = criarPedido(id(0),9,"AGUARDANDO_CONFIRMACAO",60);

        LOGGER.info("Garçom dono do pedido solicita a edição durante o Tempo de Confirmação");
        response = solicitarEdicao(token(0),pedido,"Trocar o arroz por salada");
        assertEquals(201,response.statusCode(),"Não foi possível solicitar a edição do pedido");
        assertEquals("PENDENTE",response.jsonPath().getString("status"),"Solicitação não ficou pendente");
        total = DbUtils.buscarValor("SELECT COUNT(*) FROM public.solicitacao_edicao WHERE id_pedido = ? AND status = 'PENDENTE'", pedido);
        assertEquals(1,((Number) total).intValue(),"Solicitação de edição não foi gravada");

        LOGGER.info("Valida que o gestor de pedidos recebeu a notificação da solicitação");
        response = notificacoes(token(4));
        assertEquals(200,response.statusCode(),"Gestor não conseguiu consultar as notificações");
        notificacao = "find { it.tipo == 'SOLICITACAO_EDICAO' && it.idPedido == " + pedido + " }.mensagem";
        assertNotNull(response.jsonPath().getString(notificacao),"Gestor não foi notificado da solicitação");
        assertTrue(response.jsonPath().getString(notificacao).contains("Trocar o arroz por salada"),
                "Notificação não contém a alteração pedida");
        assertTrue(response.jsonPath().getString(notificacao).contains("Mesa 7"),"Notificação não informa a mesa");

        LOGGER.info("Tenta solicitar a edição do pedido de outro garçom e aguarda o erro");
        response = solicitarEdicao(token(1),pedido,"Sem cebola");
        assertEquals(403,response.statusCode(),"Garçom solicitou a edição de pedido de outro garçom");

        LOGGER.info("Tenta solicitar a edição de pedidos que já seguiram para a cozinha e aguarda o erro");
        response = solicitarEdicao(token(0),emPreparo,"Sem cebola");
        assertEquals(409,response.statusCode(),"Edição solicitada para pedido em preparo");
        response = solicitarEdicao(token(0),expirado,"Sem cebola");
        assertEquals(409,response.statusCode(),"Edição solicitada após o fim do Tempo de Confirmação");

        LOGGER.info("Tenta solicitar a edição sem descrever a alteração e aguarda o erro");
        response = solicitarEdicao(token(0),pedido,"");
        assertEquals(400,response.statusCode(),"Edição solicitada sem descrição");

        LOGGER.info("Tenta solicitar a edição com um chef de cozinha e aguarda o erro");
        response = solicitarEdicao(token(2),pedido,"Sem cebola");
        assertEquals(403,response.statusCode(),"Chef de cozinha solicitou a edição de um pedido");

        LOGGER.info("Tenta solicitar a edição de um pedido inexistente e aguarda o erro");
        response = solicitarEdicao(token(0),Integer.MAX_VALUE,"Sem cebola");
        assertEquals(404,response.statusCode(),"Edição solicitada para pedido inexistente");
    }

    //testa o avanço do status dos itens até o pedido ficar pronto e o aviso ao garçom.
    @Test
    public void atualizarStatusItemENotificarGarcom(){
        Response response;
        Integer pedido;
        Integer itemChef;
        Integer itemOutroChef;
        Integer idNotificacao;
        String notificacao;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        pedido = criarPedido(id(0),10,"EM_PREPARO",15);
        itemChef = criarItem(pedido,1,"39.90",id(2),"NA_FILA");
        itemOutroChef = criarItem(pedido,2,"79.80",id(3),"NA_FILA");

        LOGGER.info("Tenta alterar o item alocado a outro chef e aguarda o erro");
        response = atualizarStatus(token(3),itemChef,"EM_PREPARO");
        assertEquals(403,response.statusCode(),"Chef alterou item alocado a outro chef");

        LOGGER.info("Tenta pular o status Em Preparo e aguarda o erro");
        response = atualizarStatus(token(2),itemChef,"PRONTO");
        assertEquals(409,response.statusCode(),"Item foi direto de Na Fila para Pronto");

        LOGGER.info("Chef responsável inicia o preparo e valida o registro da mudança no histórico");
        response = atualizarStatus(token(2),itemChef,"em_preparo");
        assertEquals(200,response.statusCode(),"Chef não conseguiu iniciar o preparo do item");
        assertEquals("EM_PREPARO",response.jsonPath().getString("status"),"Status do item divergente");
        assertEquals(1,contarHistorico(pedido,itemChef,"EM_PREPARO"),"Mudança de status não foi registrada com data e hora");

        LOGGER.info("Chef termina o item e valida que o pedido continua em preparo");
        response = atualizarStatus(token(2),itemChef,"PRONTO");
        assertEquals(200,response.statusCode(),"Chef não conseguiu terminar o item");
        assertEquals("EM_PREPARO",response.jsonPath().getString("statusPedido"),"Pedido ficou pronto com item pendente");

        LOGGER.info("Gestor de pedidos atualiza o item de outro chef até o pedido ficar pronto");
        response = atualizarStatus(token(4),itemOutroChef,"EM_PREPARO");
        assertEquals(200,response.statusCode(),"Gestor não conseguiu alterar o status do item");
        response = atualizarStatus(token(4),itemOutroChef,"PRONTO");
        assertEquals(200,response.statusCode(),"Gestor não conseguiu terminar o item");
        assertEquals("PRONTO",response.jsonPath().getString("statusPedido"),"Pedido não ficou pronto com todos os itens prontos");
        assertEquals("PRONTO",valorDoPedido("status",pedido),"Status do pedido não foi gravado");
        assertEquals(1,contarHistorico(pedido,null,"PRONTO"),"Mudança do pedido para pronto não foi registrada");

        LOGGER.info("Valida que o garçom que registrou o pedido foi notificado com a mesa");
        response = notificacoes(token(0));
        assertEquals(200,response.statusCode(),"Garçom não conseguiu consultar as notificações");
        notificacao = "find { it.tipo == 'PEDIDO_PRONTO' && it.idPedido == " + pedido + " }";
        assertNotNull(response.jsonPath().get(notificacao),"Garçom não foi notificado do pedido pronto");
        assertTrue(response.jsonPath().getString(notificacao + ".mensagem").contains("Mesa 10"),"Notificação não informa a mesa");
        idNotificacao = response.jsonPath().getInt(notificacao + ".id");

        LOGGER.info("Valida que outro garçom não recebeu a notificação e não pode marcá-la como lida");
        response = notificacoes(token(1));
        assertFalse(response.jsonPath().getList("idPedido",Integer.class).contains(pedido),"Outro garçom foi notificado do pedido");
        response = como(token(1)).when().put("/notificacao/" + idNotificacao + "/lida").then().extract().response();
        assertEquals(403,response.statusCode(),"Garçom marcou como lida a notificação de outro garçom");

        LOGGER.info("Garçom marca a notificação como lida e ela deixa de ficar pendente");
        response = como(token(0)).when().put("/notificacao/" + idNotificacao + "/lida").then().extract().response();
        assertEquals(204,response.statusCode(),"Garçom não conseguiu marcar a notificação como lida");
        response = notificacoes(token(0));
        assertNull(response.jsonPath().get(notificacao),"Notificação lida continua pendente");

        LOGGER.info("Tenta marcar como lida uma notificação inexistente e aguarda o erro");
        response = como(token(0)).when().put("/notificacao/" + Integer.MAX_VALUE + "/lida").then().extract().response();
        assertEquals(404,response.statusCode(),"Notificação inexistente marcada como lida");
    }

    //testa a atualização de status de itens sem chef, de pedido aguardando confirmação e com dados inválidos.
    @Test
    public void atualizarStatusItemInvalido(){
        Response response;
        Integer pedido;
        Integer semChef;
        Integer aguardando;
        Integer itemAguardando;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        pedido = criarPedido(id(0),11,"EM_PREPARO",5);
        semChef = criarItem(pedido,1,"39.90",null,"NA_FILA");
        aguardando = criarPedido(id(0),12,"AGUARDANDO_CONFIRMACAO",0);
        itemAguardando = criarItem(aguardando,1,"39.90",id(2),"NA_FILA");

        LOGGER.info("Tenta alterar um item ainda não alocado a um chef e aguarda o erro");
        response = atualizarStatus(token(4),semChef,"EM_PREPARO");
        assertEquals(409,response.statusCode(),"Item sem chef teve o status alterado");

        LOGGER.info("Tenta alterar um item de pedido que ainda não seguiu para a cozinha e aguarda o erro");
        response = atualizarStatus(token(2),itemAguardando,"EM_PREPARO");
        assertEquals(409,response.statusCode(),"Item de pedido aguardando confirmação teve o status alterado");

        LOGGER.info("Tenta usar um status que não pertence ao item e aguarda o erro");
        response = atualizarStatus(token(4),semChef,"ENTREGUE");
        assertEquals(400,response.statusCode(),"Item aceitou um status inválido");

        LOGGER.info("Tenta alterar o status do item com um garçom e aguarda o erro");
        response = atualizarStatus(token(0),itemAguardando,"EM_PREPARO");
        assertEquals(403,response.statusCode(),"Garçom alterou o status de um item");

        LOGGER.info("Tenta alterar o status de um item inexistente e aguarda o erro");
        response = atualizarStatus(token(4),Integer.MAX_VALUE,"EM_PREPARO");
        assertEquals(404,response.statusCode(),"Item inexistente teve o status alterado");
    }

    //testa se a mudança de status chega aos usuários conectados em até 5 segundos.
    @Test
    public void kanbanAtualizadoEmTempoReal(){
        Response response;
        Integer pedido;
        Integer item;
        List<String> eventosGarcom;
        List<String> eventosOutroGarcom;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        pedido = criarPedido(id(0),13,"EM_PREPARO",5);
        item = criarItem(pedido,1,"39.90",id(2),"EM_PREPARO");

        LOGGER.info("Abre a conexão de eventos do garçom e aguarda a confirmação");
        eventosGarcom = ouvirEventos(token(0));
        assertTrue(esperarEvento(eventosGarcom,"conectado"),"Conexão de eventos não foi aberta");

        LOGGER.info("Chef termina o item e valida que o kanban e a notificação chegam em até 5 segundos");
        response = atualizarStatus(token(2),item,"PRONTO");
        assertEquals(200,response.statusCode(),"Chef não conseguiu terminar o item");
        assertTrue(esperarEvento(eventosGarcom,"kanban"),"Kanban não foi atualizado em até 5 segundos");
        assertTrue(esperarEvento(eventosGarcom,"notificacao"),"Garçom não recebeu a notificação em tempo real");
    }

    //testa se o pedido segue sozinho para a cozinha ao fim do Tempo de Confirmação.
    @Test
    public void confirmacaoAutomaticaAposTempoDeConfirmacao(){
        Integer expirado;
        Integer recente;
        long limite;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        expirado = criarPedido(id(0),14,"AGUARDANDO_CONFIRMACAO",60);
        criarItem(expirado,1,"39.90",null,"NA_FILA");
        recente = criarPedido(id(0),15,"AGUARDANDO_CONFIRMACAO",0);

        LOGGER.info("Aguarda até 5 segundos o pedido expirado seguir para Em Preparo");
        limite = System.currentTimeMillis() + 5000;
        while (!"EM_PREPARO".equals(valorDoPedido("status",expirado)) && System.currentTimeMillis() < limite) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        assertEquals("EM_PREPARO",valorDoPedido("status",expirado),"Pedido não seguiu para a cozinha ao fim do Tempo de Confirmação");
        assertNotNull(valorDoPedido("confirmado_em",expirado),"Data de confirmação não foi registrada");
        assertEquals(1,contarHistorico(expirado,null,"EM_PREPARO"),"Mudança para Em Preparo não foi registrada");

        LOGGER.info("Valida que o pedido ainda dentro do Tempo de Confirmação continua aguardando");
        assertEquals("AGUARDANDO_CONFIRMACAO",valorDoPedido("status",recente),"Pedido seguiu para a cozinha antes do tempo");
    }

    //testa o caixa confirmando o pagamento de um pedido entregue, que passa a ficar encerrado.
    @Test
    public void registrarPagamento(){
        Response response;
        Integer pedido;
        Object caixa;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        pedido = criarPedido(id(0),7,"ENTREGUE",30);
        criarItem(pedido,2,"79.80",id(2),"PRONTO");
        criarItem(pedido,1,"25.00",id(2),"PRONTO");

        LOGGER.info("Caixa confirma o pagamento e aguarda o sucesso");
        response = registrarPagamento(token(5),pedido);
        assertEquals(201,response.statusCode(),"Caixa não conseguiu registrar o pagamento");
        assertEquals("ENCERRADO",response.jsonPath().getString("statusPedido"),"Pedido não foi encerrado após o pagamento");
        assertEquals(0,new BigDecimal("104.80").compareTo(new BigDecimal(response.jsonPath().getString("valor"))),
                "Valor do pagamento diferente do valor total do pedido");

        LOGGER.info("Valida no banco o pagamento com data, hora e caixa responsável e o pedido encerrado");
        caixa = DbUtils.buscarValor("SELECT id_caixa FROM public.pagamento WHERE id_pedido = ? AND pago_em IS NOT NULL", pedido);
        assertNotNull(caixa,"Pagamento não foi gravado com a data e a hora");
        assertEquals(id(5),((Number) caixa).intValue(),"Pagamento não registrou o caixa responsável");
        assertEquals("ENCERRADO",valorDoPedido("status",pedido),"Pedido não foi encerrado no banco");
        assertNotNull(valorDoPedido("encerrado_em",pedido),"Data de encerramento do pedido não foi registrada");
        assertEquals(1,contarHistorico(pedido,null,"ENCERRADO"),"Encerramento do pedido não foi registrado no histórico");

        LOGGER.info("Valida que o pedido encerrado sai dos entregues e aparece na coluna encerrada");
        response = como(token(5)).when().get(caminho + "/entregues").then().extract().response();
        assertFalse(response.jsonPath().getList("id",Integer.class).contains(pedido),"Pedido pago continua aguardando pagamento");
        response = como(token(5)).when().get(caminho + "/kanban").then().extract().response();
        assertTrue(response.jsonPath().getList("find { it.status == 'ENCERRADO' }.pedidos.id",Integer.class).contains(pedido),
            "Pedido encerrado não aparece na coluna encerrada");

        LOGGER.info("Tenta registrar o pagamento do mesmo pedido de novo e aguarda o erro");
        response = registrarPagamento(token(5),pedido);
        assertEquals(409,response.statusCode(),"Pagamento registrado duas vezes para o mesmo pedido");
        assertEquals(1,contarPagamentos(pedido),"Pedido ficou com mais de um pagamento");
    }

    //testa o pagamento de pedido não entregue, inexistente, sem token e por quem não é caixa.
    @Test
    public void registrarPagamentoInvalido(){
        Response response;
        Integer emPreparo;
        Integer entregue;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        emPreparo = criarPedido(id(0),8,"EM_PREPARO",10);
        criarItem(emPreparo,1,"39.90",id(2),"EM_PREPARO");
        entregue = criarPedido(id(0),9,"ENTREGUE",20);
        criarItem(entregue,1,"39.90",id(2),"PRONTO");

        LOGGER.info("Tenta registrar o pagamento de um pedido que ainda não foi entregue e aguarda o erro");
        response = registrarPagamento(token(5),emPreparo);
        assertEquals(409,response.statusCode(),"Pagamento registrado para pedido não entregue");
        assertEquals("EM_PREPARO",valorDoPedido("status",emPreparo),"Pedido não entregue teve o status alterado");

        LOGGER.info("Tenta registrar o pagamento de um pedido inexistente e aguarda o erro");
        response = registrarPagamento(token(5),Integer.MAX_VALUE);
        assertEquals(404,response.statusCode(),"Pagamento registrado para pedido inexistente");

        LOGGER.info("Tenta registrar o pagamento com um garçom e aguarda o erro");
        response = registrarPagamento(token(0),entregue);
        assertEquals(403,response.statusCode(),"Garçom registrou o pagamento de um pedido");

        LOGGER.info("Tenta registrar o pagamento sem token e aguarda o erro");
        response = registrarPagamento("",entregue);
        assertEquals(401,response.statusCode(),"Pagamento registrado sem autenticação");

        LOGGER.info("Garante que as tentativas inválidas não registraram pagamento");
        assertEquals("ENTREGUE",valorDoPedido("status",entregue),"Pedido entregue teve o status alterado");
        assertEquals(0,contarPagamentos(entregue),"Pagamento gravado após tentativas inválidas");
        assertEquals(0,contarPagamentos(emPreparo),"Pagamento gravado para pedido não entregue");
    }

    //testa os indicadores calculados só com os pedidos encerrados do período selecionado.
    @Test
    public void consultarEstatisticas(){
        Response response;
        Integer outroPrato;
        Integer pedido;
        LocalDateTime dia;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();
        DbUtils.executar("DELETE FROM public.prato WHERE nome = ?", nomeOutroPrato);
        outroPrato = ((Number) DbUtils.buscarValor("INSERT INTO public.prato (nome, preco) VALUES (?, 25.00) RETURNING id_prato",
                nomeOutroPrato)).intValue();
        dia = LocalDateTime.of(2001,3,10,12,0);

        pedido = criarPedidoNaData(id(0),1,"ENCERRADO",dia,20);
        criarItemDoPrato(pedido,idPrato,2,"79.80");
        criarItemDoPrato(pedido,outroPrato,1,"25.00");
        pedido = criarPedidoNaData(id(0),2,"ENCERRADO",dia.plusHours(1),40);
        criarItemDoPrato(pedido,outroPrato,4,"100.00");
        pedido = criarPedidoNaData(id(0),3,"ENCERRADO",dia.plusDays(1),30);
        criarItemDoPrato(pedido,idPrato,1,"39.90");

        LOGGER.info("Cria um pedido entregue e um encerrado fora do período, que não podem entrar no cálculo");
        pedido = criarPedidoNaData(id(0),4,"ENTREGUE",dia.plusDays(1).plusHours(2),15);
        criarItemDoPrato(pedido,outroPrato,7,"175.00");
        pedido = criarPedidoNaData(id(0),5,"ENCERRADO",dia.plusDays(10),10);
        criarItemDoPrato(pedido,idPrato,10,"399.00");

        LOGGER.info("Consulta os dados estatísticos do período com o administrador");
        response = given().queryParam("inicio","2001-03-10").queryParam("fim","2001-03-12")
                .when().get("/estatistica").then().extract().response();
        assertEquals(200,response.statusCode(),"Administrador não conseguiu consultar os dados estatísticos");
        assertEquals(3,response.jsonPath().getInt("totalPedidos"),"Quantidade de pedidos encerrados no período divergente");

        LOGGER.info("Valida os pedidos por dia, incluindo o dia sem pedidos");
        assertEquals(List.of("2001-03-10","2001-03-11","2001-03-12"),response.jsonPath().getList("pedidosPorDia.dia",String.class),
                "Dias do período divergentes");
        assertEquals(List.of(2,1,0),response.jsonPath().getList("pedidosPorDia.quantidade",Integer.class),
                "Quantidade de pedidos por dia divergente");

        LOGGER.info("Valida o tempo de espera médio entre o registro e a entrega");
        assertEquals(1800,response.jsonPath().getLong("tempoEsperaMedioSegundos"),"Tempo de espera médio divergente");

        LOGGER.info("Valida o ranking dos pratos mais pedidos");
        assertEquals(List.of(outroPrato,idPrato),response.jsonPath().getList("pratosMaisPedidos.idPrato",Integer.class),
                "Ordem dos pratos mais pedidos divergente");
        assertEquals(List.of(5,3),response.jsonPath().getList("pratosMaisPedidos.quantidade",Integer.class),
                "Quantidade dos pratos mais pedidos divergente");

        LOGGER.info("Consulta sem período e valida que são usados os últimos 30 dias");
        response = given().when().get("/estatistica").then().extract().response();
        assertEquals(200,response.statusCode(),"Não foi possível consultar os dados estatísticos sem período");
        assertEquals(LocalDate.now().toString(),response.jsonPath().getString("fim"),"Período padrão não termina hoje");
        assertEquals(30,response.jsonPath().getList("pedidosPorDia").size(),"Período padrão não tem 30 dias");
    }

    //testa as estatísticas com período invertido, sem token e com quem não é administrador.
    @Test
    public void consultarEstatisticasInvalido(){
        Response response;

        LOGGER.info("Cria as entidades necessárias para o teste");
        prepararEntidades();

        LOGGER.info("Tenta consultar com a data inicial depois da final e aguarda o erro");
        response = given().queryParam("inicio","2001-03-12").queryParam("fim","2001-03-10")
                .when().get("/estatistica").then().extract().response();
        assertEquals(400,response.statusCode(),"Estatísticas consultadas com o período invertido");

        LOGGER.info("Tenta consultar com uma data em formato inválido e aguarda o erro");
        response = given().queryParam("inicio","10/03/2001").when().get("/estatistica").then().extract().response();
        assertEquals(400,response.statusCode(),"Estatísticas consultadas com data inválida");

        LOGGER.info("Tenta consultar sem token e aguarda o erro");
        response = como("").when().get("/estatistica").then().extract().response();
        assertEquals(401,response.statusCode(),"Estatísticas consultadas sem autenticação");

        LOGGER.info("Tenta consultar com o caixa e aguarda o erro");
        response = como(token(5)).when().get("/estatistica").then().extract().response();
        assertEquals(403,response.statusCode(),"Usuário sem perfil de administrador consultou as estatísticas");
    }

}
