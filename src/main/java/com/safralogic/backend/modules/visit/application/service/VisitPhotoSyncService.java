package com.safralogic.backend.modules.visit.application.service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.visit.application.exception.VisitBusinessException;
import com.safralogic.backend.modules.visit.application.util.VisitPhotoList;
import com.safralogic.backend.modules.visit.domain.entity.Visit;
import com.safralogic.backend.modules.visit.domain.enums.VisitErrorCode;
import com.safralogic.backend.modules.storage.domain.port.StorageDeletePort;
import com.safralogic.backend.modules.storage.domain.util.ObjectKeyUtils;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class VisitPhotoSyncService {

    private final StorageDeletePort storageDeletePort;

    /**
     * Ajusta a lista de fotos da visita (só remove ou reordena) e devolve as chaves removidas. Não
     * apaga nada do storage: quem chama grava a visita primeiro e só então chama
     * {@link #deleteFromStorage}, para uma gravação recusada (412) não deixar a visita apontando
     * para foto que já sumiu.
     */
    public List<String> sync(Visit visit, List<String> remainingKeys) {
        try {
            List<String> normalizedCurrentKeys = VisitPhotoList.keys(visit.getPhotos());

            // Só remove ou reordena o que a visita já tem: chave nova pela edição
            // deixaria "adotar" a foto de outro usuário e baixá-la (SEC-02).
            Set<String> currentSet = new HashSet<>(normalizedCurrentKeys);
            List<String> keptKeys = remainingKeys.stream()
                    .map(ObjectKeyUtils::extractObjectKey)
                    .filter(currentSet::contains)
                    .distinct()
                    .toList();
            Set<String> keptSet = new HashSet<>(keptKeys);
            List<String> removedKeys = normalizedCurrentKeys.stream()
                    .filter(key -> !keptSet.contains(key))
                    .toList();

            visit.replacePhotos(VisitPhotoList.toJson(keptKeys));

            return removedKeys;
        } catch (Exception e) {
            // Antes só ia para o log e o PUT respondia 200 sem remover nada: agora a edição falha.
            log.error("Erro ao processar atualização de fotos: visitId={}", visit.getId(), e);
            throw new VisitBusinessException(VisitErrorCode.VISIT_UPDATE_FAILED,
                    "Não foi possível ler a lista de fotos da visita: id=" + visit.getId(), e);
        }
    }

    /** Apaga do storage as fotos já removidas da visita gravada; falha em uma não impede as outras. */
    public void deleteFromStorage(List<String> removedKeys) {
        removedKeys.forEach(this::deleteSilently);
    }

    private void deleteSilently(String key) {
        try {
            storageDeletePort.delete(key);
            log.info("Foto removida do storage: {}", key);
        } catch (Exception e) {
            log.warn("Falha ao remover foto do storage (objeto órfão): {}", key, e);
        }
    }
}
