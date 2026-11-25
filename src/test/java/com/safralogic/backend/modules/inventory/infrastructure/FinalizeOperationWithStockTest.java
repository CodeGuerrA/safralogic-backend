package com.safralogic.backend.modules.inventory.infrastructure;

import com.safralogic.backend.shared.CrossModulePortsTestConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.inventory.application.exception.InventoryBusinessException;
import com.safralogic.backend.modules.inventory.application.listener.OperationStatusEventListener;
import com.safralogic.backend.modules.inventory.application.service.ConsumeOperationInputsService;
import com.safralogic.backend.modules.inventory.application.service.CreateInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.FindInventoryItemService;
import com.safralogic.backend.modules.inventory.application.service.InventoryAccessGuard;
import com.safralogic.backend.modules.inventory.application.service.ReverseOperationInputsService;
import com.safralogic.backend.modules.inventory.domain.entity.InventoryItem;
import com.safralogic.backend.modules.inventory.domain.entity.OperationInput;
import com.safralogic.backend.modules.inventory.domain.enums.InputCategory;
import com.safralogic.backend.modules.inventory.domain.enums.InventoryUnit;
import com.safralogic.backend.modules.inventory.domain.port.OperationInputPort;
import com.safralogic.backend.modules.inventory.infrastructure.repository.InventoryPersistenceMapper;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.InventoryItemAdapter;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.OperationInputAdapter;
import com.safralogic.backend.modules.inventory.infrastructure.repository.adapter.StockMovementAdapter;
import com.safralogic.backend.modules.operation.application.service.FinalizeOperationService;
import com.safralogic.backend.modules.operation.application.service.FindOperationService;
import com.safralogic.backend.modules.operation.application.service.OperationAccessGuard;
import com.safralogic.backend.modules.operation.application.service.PlantingProofRecorder;
import com.safralogic.backend.modules.operation.application.service.ReopenOperationService;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.enums.OperationStatus;
import com.safralogic.backend.modules.operation.domain.enums.OperationType;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationPersistenceAdapter;
import com.safralogic.backend.modules.operation.infrastructure.adapter.OperationQueryAdapter;
import com.safralogic.backend.modules.operation.infrastructure.repository.OperationRepository;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationAIMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationDetailsMapperImpl;
import com.safralogic.backend.modules.operation.infrastructure.repository.mapper.OperationPersistenceMapperImpl;
import com.safralogic.backend.shared.sync.IfMatchPrecondition;
import com.safralogic.backend.shared.sync.SyncTestSupport;
import com.safralogic.backend.shared.sync.SyncTestSupport.Hierarchy;

/**
 * A finalização e a baixa são uma coisa só: com os serviços reais da operação e do estoque ligados pelo evento,
 * saldo insuficiente desfaz a finalização (a operação continua pendente) e reabrir devolve o insumo.
 */
@DataJpaTest
@Import({ CrossModulePortsTestConfig.class, FinalizeOperationService.class, ReopenOperationService.class, FindOperationService.class,
        OperationPersistenceAdapter.class, OperationQueryAdapter.class, OperationPersistenceMapperImpl.class,
        OperationDetailsMapperImpl.class, OperationAIMapperImpl.class, IfMatchPrecondition.class,
        OperationStatusEventListener.class, ConsumeOperationInputsService.class, ReverseOperationInputsService.class,
        CreateInventoryItemService.class, FindInventoryItemService.class, InventoryItemAdapter.class,
        StockMovementAdapter.class, OperationInputAdapter.class, InventoryPersistenceMapper.class })
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class FinalizeOperationWithStockTest {

    private static final String ANA = "ana";

    @Autowired private FinalizeOperationService finalizeService;
    @Autowired private ReopenOperationService reopenService;
    @Autowired private CreateInventoryItemService createService;
    @Autowired private FindInventoryItemService findItemService;
    @Autowired private OperationPersistenceAdapter persistence;
    @Autowired private OperationQueryAdapter query;
    @Autowired private OperationInputPort inputPort;
    @Autowired private OperationRepository operationRepository;
    @Autowired private TestEntityManager em;
    @Autowired private PlatformTransactionManager tm;
    @Autowired private javax.sql.DataSource dataSource;
    @MockitoBean private InventoryAccessGuard accessGuard;
    /** Stub da consulta "a safra aceita gravar?": sem efeito = safra em andamento. A recusa da encerrada
     *  tem testes próprios (OperationReadOnlyCycleHttpTest); aqui o assunto é a baixa do estoque. */
    @MockitoBean private OperationAccessGuard operationAccessGuard;

    /** O carimbo do ZARC só vale em plantio; aqui a finalização é de insumo e o carimbo fica de fora. */
    @MockitoBean private PlantingProofRecorder plantingProofRecorder;

    private Hierarchy hierarchy;

    @BeforeEach
    void setup() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.update("DELETE FROM operation_inputs");
        jdbc.update("DELETE FROM stock_movements");
        jdbc.update("DELETE FROM inventory_items");
        operationRepository.deleteAll();
        hierarchy = SyncTestSupport.persistHierarchy(em, tm, ANA);
    }

    private static final String NOTES = "Aplicado no talhão inteiro.";

    private Operation pendingOperation() {
        return persistence.save(Operation.builder().fieldId(hierarchy.fieldId()).type(OperationType.FERTILIZING)
                .date(LocalDate.of(2026, 3, 21)).time(LocalTime.NOON).area(BigDecimal.ONE).createdBy(ANA).build());
    }

    private InventoryItem item(String name, String quantity) {
        return createService.execute(new CreateInventoryItemService.Request(hierarchy.farmId(), name,
                InputCategory.FERTILIZER, InventoryUnit.KG, null, new BigDecimal(quantity), new BigDecimal("2"), ANA));
    }

    private OperationStatus statusOf(Long operationId) {
        return query.findById(operationId).orElseThrow().getStatus();
    }

    @Test
    void finalizingWithEnoughStock_completesTheOperation_andTakesTheStockDown() {
        Operation operation = pendingOperation();
        InventoryItem urea = item("Ureia", "100");
        inputPort.save(OperationInput.builder().operationId(operation.getId()).itemId(urea.getId())
                .quantity(new BigDecimal("30")).build());

        finalizeService.execute(operation.getId(), ANA, NOTES);

        assertThat(statusOf(operation.getId())).isEqualTo(OperationStatus.COMPLETED);
        assertThat(findItemService.execute(urea.getId(), ANA).getBalance()).isEqualByComparingTo("70");
    }

    @Test
    void retryingTheSameFinalization_doesNotTakeTheStockDownTwice() {
        Operation operation = pendingOperation();
        InventoryItem urea = item("Ureia", "100");
        inputPort.save(OperationInput.builder().operationId(operation.getId()).itemId(urea.getId())
                .quantity(new BigDecimal("30")).build());

        finalizeService.execute(operation.getId(), ANA, NOTES);
        finalizeService.execute(operation.getId(), ANA, NOTES);

        assertThat(findItemService.execute(urea.getId(), ANA).getBalance()).isEqualByComparingTo("70");
    }

    @Test
    void finalizingWithoutEnoughStock_leavesTheOperationPending() {
        Operation operation = pendingOperation();
        InventoryItem urea = item("Ureia", "10");
        inputPort.save(OperationInput.builder().operationId(operation.getId()).itemId(urea.getId())
                .quantity(new BigDecimal("30")).build());

        assertThatThrownBy(() -> finalizeService.execute(operation.getId(), ANA, NOTES)).isInstanceOfSatisfying(
                InventoryBusinessException.class,
                e -> assertThat(e.getHttpStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));

        assertThat(statusOf(operation.getId())).isEqualTo(OperationStatus.PENDING);
        assertThat(findItemService.execute(urea.getId(), ANA).getBalance()).isEqualByComparingTo("10");
    }

    @Test
    void anOperationWithoutInputs_finalizesAsBefore() {
        Operation operation = pendingOperation();

        finalizeService.execute(operation.getId(), ANA, NOTES);

        assertThat(statusOf(operation.getId())).isEqualTo(OperationStatus.COMPLETED);
    }

    @Test
    void reopeningTheOperation_givesTheInputBack() {
        Operation operation = pendingOperation();
        InventoryItem urea = item("Ureia", "100");
        inputPort.save(OperationInput.builder().operationId(operation.getId()).itemId(urea.getId())
                .quantity(new BigDecimal("30")).build());
        finalizeService.execute(operation.getId(), ANA, NOTES);

        reopenService.execute(operation.getId(), ANA);

        assertThat(statusOf(operation.getId())).isEqualTo(OperationStatus.PENDING);
        assertThat(findItemService.execute(urea.getId(), ANA).getBalance()).isEqualByComparingTo("100");
    }
}
