package com.safralogic.backend.modules.field.domain.port;

import java.util.Collection;
import java.util.List;

/** Papel de quem só precisa dos ids dos talhões ativos de uma ou mais fazendas (a trava de exclusão da fazenda e do produtor). */
public interface FieldIdsByFarmsReader {

    List<Long> findFieldIdsByFarmIds(Collection<Long> farmIds);
}
