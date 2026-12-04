package br.ufla.inovatech.validacao;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Garante que o valor do campo ainda não existe no banco para a entidade informada.
 * Em rotas com {id} na URL (ex.: PUT /usuario/{id}), o próprio registro é ignorado,
 * permitindo salvar sem trocar o valor.
 */
@Documented
@Constraint(validatedBy = UnicoValidator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface Unico {

    //mensagem de erro quando o valor já existe.
    String message() default "Valor já cadastrado";

    //grupos de validação exigidos pelo bean validation.
    Class<?>[] groups() default {};

    //payload exigido pelo bean validation.
    Class<? extends Payload>[] payload() default {};

    //entidade JPA onde o valor será procurado.
    Class<?> entidade();

    //nome do atributo na entidade, não da coluna no banco.
    String campo();

    //nome do atributo de id na entidade.
    String campoId() default "id";

    //nome da variável da url que contém o id do registro sendo editado.
    String variavelCaminho() default "id";
}
