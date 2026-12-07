package br.ufla.inovatech.testeCaixaPreta;

import java.io.File;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import org.junit.jupiter.api.BeforeAll;

import io.restassured.RestAssured;
import static io.restassured.RestAssured.given;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

public abstract class BaseTeste {

    private static final Logger LOGGER = Logger.getLogger(BaseTeste.class.getName());
    private static final Set<String> CAMPOS_UNICOS_USUARIO = Set.of("cpf", "login_usuario", "email");
    private static Set<EntidadeTestes> cleanEntity;

    //faz o login como administrador e configura o token usado em todas as requisições.
    @BeforeAll
    public static void setup(){
        Response tempResponse;

        LOGGER.info("\n******************************\nSetup inicial\n******************************");

        // URL da API do InovaTech. Para outra porta/host: mvn test -Dapi.url=http://localhost:8091
        RestAssured.reset();
        RestAssured.baseURI = System.getProperty("api.url", "http://localhost:8080");
        tempResponse = fillFormAuthAndGet(getPayload("login.json"),"/usuario/login");
        assertEquals(200,tempResponse.getStatusCode(),"Usuário não foi logado");
        RestAssured.requestSpecification = new RequestSpecBuilder()
                .addHeader("Authorization", "Bearer " + tempResponse.jsonPath().getString("token"))
                .setContentType(ContentType.JSON)
                .build();
        cleanEntity = new LinkedHashSet<>();
    }

    //envia um PUT com a entidade e a guarda para limpeza se der certo.
    public Response putAndGet(EntidadeTestes data, String path){
        Response tempResponse;

        tempResponse = given().contentType("application/json").body(data).when().put(path + "/" + data.getId()).then().extract().response();

        if(List.of(200,201,204).contains(tempResponse.statusCode())){
            cleanEntity.add(data);
        }
        return tempResponse;
    }

    //envia um DELETE da entidade e a tira da lista de limpeza se der certo.
    public Response delete(EntidadeTestes data, String path){
        Response tempResponse;

        assertNotNull(data.getId(), "A entidade precisa de id para ser removida");

        tempResponse = given().when().delete(path + "/" + data.getId()).then().extract().response();
        assertNotNull(tempResponse, "Não foi possível remover a entidade");

        if(List.of(200,204).contains(tempResponse.statusCode())){
            // Compara por tipo + id (e não pelo objeto), cobrindo cópias da mesma entidade.
            cleanEntity.removeIf(e -> e.getClass().equals(data.getClass()) && data.getId().equals(e.getId()));
        }
        return tempResponse;
    }

    //envia um POST com o payload, usado no login.
    public static Response fillFormAuthAndGet(File data, String path){
        Response tempResponse;

        tempResponse = given().contentType("application/json").body(data).when().post(path).then().extract().response();
        assertNotNull(tempResponse,"Não foi autenticar");
        return tempResponse;
    }

    //envia um POST com a entidade, guardando o id retornado para a limpeza.
    public static Response fillFormAndGet(EntidadeTestes data, String path){
        Response tempResponse;

        tempResponse = given().contentType("application/json").body(data).when().post(path).then().extract().response();
        assertNotNull(tempResponse,"Não foi possível criar a entidade");

        if(List.of(200,201,204).contains(tempResponse.statusCode())){
            cleanEntity.add(data);
            // Nem toda resposta traz "id" (ex.: /cadastro e /login devolvem só o token).
            Object id = tempResponse.jsonPath().get("id");
            if (id instanceof Number numero) {
                data.setId(numero.intValue());
            }
        }

        return tempResponse;
    }

    //apaga do banco os registros com o valor informado antes do teste.
    public static void cleanBefore(EntidadeTestes testEntity, String field, String content){
        int rows;
        String tableName = testEntity.tabela();

        assertNotNull(tableName,"Erro ao coletar nome da entidade");

        rows = ((Number)DbUtils.buscarValor("SELECT COUNT(*) FROM public." + tableName + " WHERE " + field + " = ?", content)).intValue();

        if(rows > 0) {
            LOGGER.info("Removendo " + rows + " registro(s) de " + tableName + " com " + field + " = " + content);
            if ("usuario".equals(tableName) && CAMPOS_UNICOS_USUARIO.contains(field)) {
                limparDependenciasUsuario(field, content);
            }
            DbUtils.executar("DELETE FROM public." + tableName + " WHERE " + field + " = ?", content);
        }
    }

    private static void limparDependenciasUsuario(String field, String content) {
        String usuarios = "(SELECT id_usuario FROM public.usuario WHERE " + field + " = ?)";

        DbUtils.executar("DELETE FROM public.pagamento WHERE id_caixa IN " + usuarios
                + " OR id_pedido IN (SELECT id_pedido FROM public.pedido WHERE id_garcom IN " + usuarios + ")",
                content, content);
        DbUtils.executar("DELETE FROM public.solicitacao_edicao WHERE id_garcom IN " + usuarios, content);
        DbUtils.executar("UPDATE public.solicitacao_edicao SET id_gestor = NULL WHERE id_gestor IN " + usuarios, content);
        DbUtils.executar("DELETE FROM public.solicitacao_exclusao WHERE id_garcom IN " + usuarios, content);
        DbUtils.executar("UPDATE public.solicitacao_exclusao SET id_gestor = NULL WHERE id_gestor IN " + usuarios, content);
        DbUtils.executar("DELETE FROM public.pedido WHERE id_garcom IN " + usuarios, content);
        DbUtils.executar("UPDATE public.pedido SET id_ultimo_editor = NULL WHERE id_ultimo_editor IN " + usuarios, content);
        DbUtils.executar("UPDATE public.pedido SET id_gestor_responsavel = NULL WHERE id_gestor_responsavel IN " + usuarios,
                content);
        DbUtils.executar("UPDATE public.pedido SET id_chef = NULL WHERE id_chef IN " + usuarios, content);
        DbUtils.executar("UPDATE public.item_pedido SET id_chef = NULL WHERE id_chef IN " + usuarios, content);
    }

    //apaga do banco as entidades criadas durante o teste.
    @AfterEach
    public void TearDown() {
        LOGGER.info("Executando a limpeza das entidades utilizadas no teste");

        for (EntidadeTestes e : cleanEntity) {
            if (e.getId() == null) {
                LOGGER.warning("Entidade de " + e.tabela() + " sem id, não foi possível removê-la automaticamente."
                        + " Use cleanBefore com um campo único (ex.: cpf).");
                continue;
            }
            DbUtils.executar("DELETE FROM public." + e.tabela() + " WHERE " + e.colunaId() + " = ?", e.getId());
        }

        cleanEntity.clear();
    }

    //carrega um arquivo de payload da pasta de recursos de teste.
    public static File getPayload(String name){
        String caminho = "payload/" + name;

        URL url = BaseTeste.class.getClassLoader().getResource(caminho);
        if (url != null) {
            try {
                return Paths.get(url.toURI()).toFile();
            } catch (URISyntaxException e) {
                throw new IllegalStateException("Caminho inválido para o payload: " + url, e);
            }
        }

        Path origem = Paths.get("src", "test", "resources", caminho);
        if (Files.exists(origem)) {
            return origem.toFile();
        }

        throw new IllegalArgumentException("Payload não encontrado: " + caminho
                + " (procurado no classpath e em " + origem.toAbsolutePath() + ")");
    }

}