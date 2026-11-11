package com.safralogic.backend.modules.storage.domain.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** O texto do prefixo está gravado nas chaves que já existem no storage: renomear a constante não o altera. */
class StorageFolderTest {

    @Test
    void persistedPrefixes_stayInPortuguese() {
        assertThat(StorageFolder.REPORTS.prefix()).isEqualTo("relatorios-");
        assertThat(StorageFolder.PHOTOS.prefix()).isEqualTo("fotos-");
        assertThat(StorageFolder.SOIL_ANALYSES.prefix()).isEqualTo("analises-solo-");
    }

    @Test
    void onlyTheFoldersInUseExist() {
        assertThat(StorageFolder.values()).hasSize(3);
    }
}
