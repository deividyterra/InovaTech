package br.ufla.inovatech.testeCaixaPreta;

import java.util.Locale;

public abstract class EntidadeTestes {

    private  Integer id;

    //cria a entidade já com o id informado.
    public EntidadeTestes(Integer id){
        this.id = id;
    }

    //cria a entidade sem id.
    public EntidadeTestes(){}

    //retorna o id da entidade.
    public Integer getId() {
        return id;
    }

    //altera o id da entidade.
    public void setId(Integer id) {
        this.id = id;
    }

    //retorna o nome da tabela da entidade, sem ser getter para não ir no json enviado à api.
    public String tabela() {
        return getClass().getSimpleName().toLowerCase(Locale.ROOT);
    }

    //retorna o nome da chave primária, que por padrão é id_ mais o nome da tabela.
    public String colunaId() {
        return "id_" + tabela();
    }
}
