package com.safralogic.backend.modules.farm.api.dto.request;

/**
 * Single source of the accepted UF codes for farm requests. Applied only on
 * create/update input: reading old records never goes through it.
 */
final class BrazilianState {

    static final String UF_REGEXP = "^(AC|AL|AP|AM|BA|CE|DF|ES|GO|MA|MT|MS|MG|PA|PB|PR|PE|PI|RJ|RN|RS|RO|RR|SC|SP|SE|TO)$";

    static final String UF_MESSAGE = "Informe uma UF válida, como MG ou SP.";

    private BrazilianState() {
    }
}
