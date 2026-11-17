package com.safralogic.backend.modules.zarc.application.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.safralogic.backend.modules.zarc.domain.model.ZarcFieldProfile;
import com.safralogic.backend.modules.zarc.domain.port.ZarcFieldProfileWriter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Grava o perfil ZARC do talhão (manejo e nível de manejo). Idempotente; talhão de outra conta é 404, antes de gravar. */
@Slf4j
@Service
@RequiredArgsConstructor
public class SaveFieldZarcProfileService {

    private final FieldZarcContextResolver contextResolver;
    private final ZarcFieldProfileWriter profileWriter;

    @Transactional
    public ZarcFieldProfile execute(Long fieldId, String userId, ZarcFieldProfile profile) {
        contextResolver.resolve(fieldId, userId);
        profileWriter.save(fieldId, profile, userId);
        log.info("context=SaveFieldZarcProfileService, action=execute, fieldId={}, management={}", fieldId,
                profile.management());
        return profile;
    }
}
