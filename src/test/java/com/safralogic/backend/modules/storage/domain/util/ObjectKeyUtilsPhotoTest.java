package com.safralogic.backend.modules.storage.domain.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;


/**
 * A chave antiga era "fotos/{dia}-{posição na visita}": a primeira foto de duas
 * visitas no mesmo dia tinha a mesma chave e a segunda sobrescrevia a primeira
 * no storage (e a chave era fácil de adivinhar). Agora cada foto tem chave única.
 */
class ObjectKeyUtilsPhotoTest {

    @Test
    void twoPhotosOnTheSameDay_getDifferentKeys() {
        String first = ObjectKeyUtils.generatePhoto(StorageFolder.PHOTOS, "IMG_0001.JPG");
        String second = ObjectKeyUtils.generatePhoto(StorageFolder.PHOTOS, "IMG_0001.JPG");

        assertThat(first).isNotEqualTo(second);
        assertThat(first).startsWith(StorageFolder.PHOTOS.prefix()).endsWith(".jpg");
    }

    /* A extensão vem do nome enviado pelo cliente: nada de barra ou ponto entra na chave. */
    @Test
    void extensionWithPathCharacters_fallsBackToJpg() {
        String key = ObjectKeyUtils.generatePhoto(StorageFolder.PHOTOS, "foto.jpg/../../relatorios/x");

        assertThat(key).endsWith(".jpg").doesNotContain("..").doesNotContain("relatorios");
    }
}
