package com.safralogic.backend.modules.field.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.safralogic.backend.modules.field.domain.entity.Field;

/** Papel de quem lista, por página, os talhões de uma fazenda do usuário (hoje, o relatório); confere o dono. */
public interface FarmFieldPageLister {

    Page<Field> listFields(Long farmId, String userId, Pageable pageable);
}
