package com.safralogic.backend.modules.producer.application.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.domain.dto.response.ProducerResponseDetails;
import com.safralogic.backend.modules.producer.domain.port.ProducerListPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável por buscar todos os produtores de um usuário
 * com seus detalhes completos (DTO).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FindAllProducerDetailsService {

    private final ProducerListPort listPort;

    /**
     * Busca todos os produtores ativos do usuário informado.
     *
     * @param userId ID do usuário autenticado
     * @return Lista de detalhes dos produtores encontrados
     */
    public List<ProducerResponseDetails> execute(String userId) {
        log.info("Buscando detalhes de todos os produtores: userId={}", userId);
        return listPort.findAllDetailsByUserId(userId);
    }
}
