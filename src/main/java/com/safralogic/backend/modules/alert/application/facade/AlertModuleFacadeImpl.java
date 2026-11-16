package com.safralogic.backend.modules.alert.application.facade;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.alert.application.service.CountUnreadAlertsService;
import com.safralogic.backend.modules.alert.application.service.ListAlertsService;
import com.safralogic.backend.modules.alert.application.service.MarkAlertReadService;
import com.safralogic.backend.modules.alert.application.service.MarkAllAlertsReadService;
import com.safralogic.backend.modules.alert.domain.entity.Alert;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class AlertModuleFacadeImpl implements AlertModuleFacade {

    private final ListAlertsService listService;
    private final CountUnreadAlertsService countUnreadService;
    private final MarkAlertReadService markReadService;
    private final MarkAllAlertsReadService markAllReadService;

    @Override
    public Page<Alert> list(String userId, boolean includeResolved, Pageable pageable) {
        return listService.execute(userId, includeResolved, pageable);
    }

    @Override
    public long countUnread(String userId) {
        return countUnreadService.execute(userId);
    }

    @Override
    public Alert markRead(Long alertId, String userId) {
        return markReadService.execute(alertId, userId);
    }

    @Override
    public int markAllRead(String userId) {
        return markAllReadService.execute(userId);
    }
}
