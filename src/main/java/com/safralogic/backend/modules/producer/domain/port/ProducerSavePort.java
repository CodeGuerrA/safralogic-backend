package com.safralogic.backend.modules.producer.domain.port;

import com.safralogic.backend.modules.producer.domain.entity.Producer;

public interface ProducerSavePort {
    Producer save(Producer producer);
}
