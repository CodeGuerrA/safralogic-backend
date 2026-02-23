package com.safralogic.backend.modules.user.domain.port.persistence;

import com.safralogic.backend.modules.user.domain.entity.User;

public interface UserSavePort {
    User save(User user);

}
