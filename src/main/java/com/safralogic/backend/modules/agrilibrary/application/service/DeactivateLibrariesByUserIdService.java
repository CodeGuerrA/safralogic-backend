package com.safralogic.backend.modules.agrilibrary.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.agrilibrary.domain.entity.AgriculturalLibrary;
import com.safralogic.backend.modules.agrilibrary.domain.port.FindAgriLibraryPort;
import com.safralogic.backend.modules.agrilibrary.domain.port.SaveAgriLibraryPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por inativar todas as bibliotecas de um usuário.
 * Utilizado na cascata de inativação de usuários (User → AgriculturalLibrary).
 *
 * <p>
 * Utiliza {@code saveAll} em batch ao invés de N saves individuais para evitar
 * N+1 queries ao banco durante a cascata de soft delete.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeactivateLibrariesByUserIdService {

    private final FindAgriLibraryPort findPort;
    private final SaveAgriLibraryPort savePort;

    /**
     * Inativa (Soft Delete) todas as bibliotecas agrícolas vinculadas ao userId.
     * Aplica soft delete em batch para garantir performance.
     *
     * @param userId O ID do usuário sendo inativado
     */
    public void execute(String userId) {
        log.info("Iniciando inativacao em cascata de bibliotecas do usuario: userId={}", userId);

        List<AgriculturalLibrary> libraries = findPort.findByUserId(userId);

        if (libraries.isEmpty()) {
            log.info("Nenhuma biblioteca encontrada para inativar. userId={}", userId);
            return;
        }

        // Aplica o soft delete em memória em todas as bibliotecas antes de persistir em
        // batch
        libraries.forEach(AgriculturalLibrary::deactivate);
        savePort.saveAll(libraries);

        log.info("Inativadas {} bibliotecas do usuario em batch: userId={}", libraries.size(), userId);
    }
}
