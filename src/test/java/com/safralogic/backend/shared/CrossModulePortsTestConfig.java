package com.safralogic.backend.shared;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;

import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter.AgriLibraryLookupAdapter;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.adapter.AgriculturalLibraryPersistenceAdapter;
import com.safralogic.backend.modules.agrilibrary.infrastructure.repository.mapper.AgriculturalLibraryPersistenceMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmContextAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmCountsByProducerAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmLookupAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.adapter.FarmQueryAdapter;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmDetailsMapperImpl;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmFieldCountEnricher;
import com.safralogic.backend.modules.farm.infrastructure.repository.mapper.FarmPersistenceMapperImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldContextAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldCountsByFarmAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldOwnershipAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.adapter.FieldQueryAdapter;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldMapperDetailsImpl;
import com.safralogic.backend.modules.field.infrastructure.repository.mapper.FieldPersistenceMapperImpl;
import com.safralogic.backend.modules.producer.infrastructure.repository.adapter.ProducerLookupAdapter;
import com.safralogic.backend.modules.producer.infrastructure.repository.adapter.ProducerQueryAdapter;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerFarmCountEnricher;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerMapperDetailsImpl;
import com.safralogic.backend.modules.producer.infrastructure.repository.mapper.ProducerPersistenceMapperImpl;
import com.safralogic.backend.modules.visit.infrastructure.repository.mapper.VisitLibraryNameEnricher;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;

/**
 * Os adaptadores que um módulo chama no outro (a Fase 2 trocou as associações JPA entre módulos por portas):
 * quem testa um adaptador de operação, safra, visita ou talhão num slice de JPA importa isto para ter o talhão,
 * a fazenda, o produtor e a biblioteca respondendo pelas portas, sobre o mesmo banco do teste.
 */
@TestConfiguration
@Import({ FieldQueryAdapter.class, FieldContextAdapter.class, FieldOwnershipAdapter.class, FieldCountsByFarmAdapter.class, FieldPersistenceMapperImpl.class, FieldMapperDetailsImpl.class,
        FarmQueryAdapter.class, FarmContextAdapter.class, FarmLookupAdapter.class, FarmPersistenceMapperImpl.class, FarmDetailsMapperImpl.class,
        FarmFieldCountEnricher.class, FarmCountsByProducerAdapter.class, ProducerFarmCountEnricher.class,
        ProducerQueryAdapter.class, ProducerLookupAdapter.class, ProducerPersistenceMapperImpl.class, ProducerMapperDetailsImpl.class,
        AgriculturalLibraryPersistenceAdapter.class, AgriLibraryLookupAdapter.class, AgriculturalLibraryPersistenceMapperImpl.class,
        VisitLibraryNameEnricher.class, IfMatchPrecondition.class })
public class CrossModulePortsTestConfig {
}
