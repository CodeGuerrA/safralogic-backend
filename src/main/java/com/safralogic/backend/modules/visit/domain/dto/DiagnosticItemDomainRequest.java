package com.safralogic.backend.modules.visit.domain.dto;

import com.safralogic.backend.modules.visit.domain.enums.SeverityLevel;

public record DiagnosticItemDomainRequest(String name, SeverityLevel nivel) {}
