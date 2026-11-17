package com.safralogic.backend.modules.field.application.facade;

import com.safralogic.backend.modules.field.domain.dto.request.CreateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.dto.request.UpdateFieldDomainRequest;
import com.safralogic.backend.modules.field.domain.entity.Field;

/** Papel de quem cadastra e corrige talhões e confere o estado atual antes (hoje, as ferramentas do assistente). */
public interface FieldRegistrar extends OwnedFieldFinder {

    Field createField(CreateFieldDomainRequest request);

    Field updateField(UpdateFieldDomainRequest request);
}
