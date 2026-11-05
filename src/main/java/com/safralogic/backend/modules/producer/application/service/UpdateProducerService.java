package com.safralogic.backend.modules.producer.application.service;

import org.springframework.stereotype.Service;

import com.safralogic.backend.modules.producer.application.exception.ProducerNotFoundException;
import com.safralogic.backend.modules.producer.application.validator.ProducerDocumentUpdateValidator;
import com.safralogic.backend.modules.producer.application.validator.ProducerEmailUpdateValidator;
import com.safralogic.backend.modules.producer.domain.dto.request.UpdateProducerDomainRequest;
import com.safralogic.backend.modules.producer.domain.entity.Producer;
import com.safralogic.backend.modules.producer.domain.enums.ProducerErrorCode;
import com.safralogic.backend.modules.producer.domain.port.ProducerFindPort;
import com.safralogic.backend.modules.producer.domain.port.ProducerUpdatePort;
import com.safralogic.backend.modules.user.domain.service.EmailNormalizer;
import com.safralogic.backend.shared.util.DocumentHashingUtil;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Serviço responsável pela atualização de dados de um produtor existente.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UpdateProducerService {

    private final ProducerUpdatePort updatePort;
    private final ProducerEmailUpdateValidator emailUpdateValidator;
    private final ProducerDocumentUpdateValidator documentUpdateValidator;
    private final ProducerFindPort findPort;
    private final DocumentHashingUtil documentHashingUtil;

    /**
     * Atualiza os dados de um produtor existente.
     *
     * @param request dados para atualização
     * @return produtor atualizado
     * @throws ProducerNotFoundException se o produtor não existir ou estiver
     *                                   inativo
     */
    public Producer execute(UpdateProducerDomainRequest request) {
        log.info("Iniciando atualizacao de produtor: id={}, userId={}", request.id(), request.userId());

        Producer producer = findPort.findById(request.id(), request.userId())
                .orElseThrow(() -> new ProducerNotFoundException(ProducerErrorCode.PRODUCER_NOT_FOUND,
                        "Produtor não encontrado", request.id()));

        /*
         * Documento ausente significa "não mexer nele", e não "apagar".
         *
         * A edição não pede mais CPF/CNPJ: o valor é guardado como hash
         * irreversível (HMAC com pepper, por LGPD), então não há como exibi-lo
         * para o usuário conferir e reenviar. Sem esta guarda, hash(null)
         * estouraria e hash("") gravaria o hash de string vazia por cima do
         * documento real -- perda silenciosa de dado.
         */
        boolean documentoInformado = request.document() != null && !request.document().isBlank();
        String hashedDocument = documentoInformado
                ? documentHashingUtil.hash(request.document())
                : producer.getDocument();

        emailUpdateValidator.validate(producer, request.email());
        // Revalidar um documento que não mudou o compararia consigo mesmo.
        if (documentoInformado) {
            documentUpdateValidator.validate(producer, hashedDocument);
        }

        producer.update(
                request.name(),
                EmailNormalizer.normalize(request.email()),
                request.whatsapp(),
                hashedDocument,
                documentoInformado ? request.documentType() : producer.getDocumentType());

        Producer updatedProducer = updatePort.update(producer);

        log.info("Produtor atualizado com sucesso: id={}", request.id());
        return updatedProducer;
    }
}
