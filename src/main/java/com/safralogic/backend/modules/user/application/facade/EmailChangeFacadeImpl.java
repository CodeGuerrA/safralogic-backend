package com.safralogic.backend.modules.user.application.facade;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.safralogic.backend.modules.user.application.service.emailchange.EmailChangeCancellationService;
import com.safralogic.backend.modules.user.application.service.emailchange.EmailChangeConfirmationService;
import com.safralogic.backend.modules.user.application.service.emailchange.EmailChangeRequestService;
import com.safralogic.backend.modules.user.domain.dto.EmailChangeConfirmationResult;
import com.safralogic.backend.modules.user.domain.dto.PendingEmailChange;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class EmailChangeFacadeImpl implements EmailChangeFacade {

    private final EmailChangeRequestService requestService;
    private final EmailChangeConfirmationService confirmationService;
    private final EmailChangeCancellationService cancellationService;

    @Override
    public PendingEmailChange requestChange(String userId, String newEmail, String currentPassword) {
        return requestService.request(userId, newEmail, currentPassword);
    }

    @Override
    public Optional<PendingEmailChange> findPending(String userId) {
        return requestService.findPending(userId);
    }

    @Override
    public EmailChangeConfirmationResult confirmChange(String token) {
        return confirmationService.confirm(token);
    }

    @Override
    public void cancelChangeByToken(String token) {
        cancellationService.cancelByToken(token);
    }

    @Override
    public void cancelOwnChange(String userId) {
        cancellationService.cancelOwn(userId);
    }
}
