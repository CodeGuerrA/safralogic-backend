package com.safralogic.backend.modules.field.application.facade;

/** Papel de quem só precisa do nome (identificação) de um talhão, sem a entidade (hoje, o relatório); confere o dono. */
public interface FieldIdentificationReader {

    /** A identificação do talhão do usuário; o de outra conta e o que não existe respondem igual (404). */
    String findFieldIdentification(Long id, String userId);
}
