package com.safralogic.backend.modules.farm.domain.port;

import java.util.List;

/** Papel de quem só precisa saber quais fazendas ativas um produtor tem (a trava de exclusão do produtor). */
public interface FarmIdsByProducerReader {

    List<Long> findIdsByProducerId(Long producerId);
}
