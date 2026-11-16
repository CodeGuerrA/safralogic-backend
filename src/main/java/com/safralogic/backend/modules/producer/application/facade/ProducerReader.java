package com.safralogic.backend.modules.producer.application.facade;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

/** Papel de quem lê um produtor pelo id; confere o dono. */
public interface ProducerReader {

    Producer findProducerById(Long id, String userId);
}
