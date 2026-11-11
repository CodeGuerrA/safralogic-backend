package com.safralogic.backend.modules.visit.api.mapper;

import java.util.List;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.visit.application.util.VisitPhotoList;

/**
 * Conversor JSON ↔ List&lt;String&gt; para o campo fotos.
 * Registrado via MapStruct {@code uses} — o mapper permanece puro; a leitura é a de {@link VisitPhotoList}.
 */
@Component
public class PhotosJsonConverter {

    public List<String> jsonToPhotoList(String json) {
        return VisitPhotoList.keysOrEmpty(json);
    }
}
