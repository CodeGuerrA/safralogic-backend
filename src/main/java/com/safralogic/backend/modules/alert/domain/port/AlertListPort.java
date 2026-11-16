package com.safralogic.backend.modules.alert.domain.port;

import com.safralogic.backend.modules.alert.domain.entity.Alert;
import com.safralogic.backend.shared.pagination.PageQuery;
import com.safralogic.backend.shared.pagination.PageResult;

public interface AlertListPort {

    /** Não lidos primeiro, depois os mais recentes. Sem {@code includeResolved}, só os abertos. */
    PageResult<Alert> listByUser(String userId, boolean includeResolved, PageQuery pageQuery);

    /** Abertos e não lidos: o número do sino. */
    long countUnread(String userId);
}
