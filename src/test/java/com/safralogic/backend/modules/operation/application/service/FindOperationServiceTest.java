package com.safralogic.backend.modules.operation.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.safralogic.backend.modules.operation.application.exception.OperationNotFoundException;
import com.safralogic.backend.modules.operation.domain.entity.Operation;
import com.safralogic.backend.modules.operation.domain.port.OperationForUpdateReader;
import com.safralogic.backend.modules.operation.fixture.OperationFixture;

@ExtendWith(MockitoExtension.class)
class FindOperationServiceTest {

    private static final String DONO = "dono-abc";
    private static final String OUTRO_USUARIO = "intruso-xyz";

    @Mock
    private OperationForUpdateReader findPort;

    @InjectMocks
    private FindOperationService service;

    @Test
    void execute_owner_returnsOperation() {
        Operation operation = OperationFixture.validPlantingOperation();
        when(findPort.findByIdAndUserId(1L, DONO)).thenReturn(Optional.of(operation));

        assertThat(service.execute(1L, DONO)).isEqualTo(operation);
    }

    /*
     * O acesso por ID precisa filtrar pelo dono na consulta, e não só depois de
     * carregar: buscar por id e conferir em memória ainda vazaria a existência do
     * registro alheio, e era assim que os endpoints de ler/editar/finalizar/
     * excluir operação estavam — recebiam o userId e o ignoravam.
     */
    @Test
    void execute_operationFromAnotherUser_throwsNotFound() {
        when(findPort.findByIdAndUserId(1L, OUTRO_USUARIO)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.execute(1L, OUTRO_USUARIO))
                .isInstanceOf(OperationNotFoundException.class);
    }

    @Test
    void execute_qualquerBusca_consultaSempreComOUsuario() {
        // Trava a regressão silenciosa: trocar a consulta por um findById sem dono
        // mantém os outros testes verdes, porque o mock devolveria a operação de
        // qualquer forma.
        when(findPort.findByIdAndUserId(7L, DONO)).thenReturn(Optional.of(OperationFixture.validPlantingOperation()));

        service.execute(7L, DONO);

        verify(findPort).findByIdAndUserId(7L, DONO);
    }
}
