package com.safralogic.backend.modules.reports.api.dto;

import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReportRequestDTO {
    private Long farmId;
    private List<Long> fieldIds;
    private Long cycleId;
}
