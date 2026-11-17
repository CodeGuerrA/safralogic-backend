package com.safralogic.backend.modules.zarc.domain.port;

import java.util.Map;

import com.safralogic.backend.modules.zarc.domain.model.ZarcCrop;

/**
 * Contagem da leitura: linhas de dados lidas, linhas das culturas do sistema que vieram malformadas e foram
 * puladas, e as linhas aceitas por cultura.
 */
public record ReadStats(long linesRead, long discarded, Map<ZarcCrop, Long> acceptedByCrop) {

    public long accepted() {
        return acceptedByCrop.values().stream().mapToLong(Long::longValue).sum();
    }
}
