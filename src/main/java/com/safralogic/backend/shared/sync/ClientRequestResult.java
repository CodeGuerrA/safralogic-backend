package com.safralogic.backend.shared.sync;

/**
 * Resultado de uma criação idempotente. {@code created} é falso quando o envio repetia um
 * clientRequestId já aceito: nada foi criado e {@code value} é o registro da primeira vez.
 */
public record ClientRequestResult<T>(T value, boolean created) {
}
