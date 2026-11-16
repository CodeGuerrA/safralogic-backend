package com.safralogic.backend.modules.operation.api.dto.request;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

/**
 * Regra única do custo da operação em reais: não negativo, até 10 dígitos inteiros e 2 casas (centavos). Vale para
 * criar, editar e corrigir só o custo; {@code null} passa (sem custo). Cada restrição composta mantém a sua mensagem.
 */
@Documented
@Constraint(validatedBy = {})
@Target({ ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT })
@Retention(RetentionPolicy.RUNTIME)
@DecimalMin(value = "0.00", message = "O custo não pode ser negativo.")
@Digits(integer = 10, fraction = 2, message = "O custo deve ter até 10 dígitos inteiros e 2 casas decimais (centavos).")
public @interface ValidCost {

    String message() default "Custo inválido.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
