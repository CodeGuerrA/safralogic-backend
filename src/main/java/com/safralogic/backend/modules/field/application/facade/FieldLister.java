package com.safralogic.backend.modules.field.application.facade;

import java.util.List;

import com.safralogic.backend.modules.field.domain.entity.Field;

/** Papel de quem lista todos os talhões do usuário (hoje, o assistente, para achar um pelo nome). */
public interface FieldLister {

    List<Field> listFields(String userId);
}
