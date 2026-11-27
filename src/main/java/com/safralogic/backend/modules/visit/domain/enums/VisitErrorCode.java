package com.safralogic.backend.modules.visit.domain.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum VisitErrorCode {

    VISIT_NOT_FOUND("visit.not-found"),
    VISIT_NO_ACTIVE_CYCLE("visit.no-active-cycle"),
    VISIT_ALREADY_FINALIZED("visit.already-finalized"),
    VISIT_AGRILIBRARY_ITEM_NOT_FOUND("visit.agrilibrary-item-not-found"),
    VISIT_CREATE_FAILED("visit.create-failed"),
    VISIT_READ_FAILED("visit.read-failed"),
    VISIT_UPDATE_FAILED("visit.update-failed"),
    VISIT_PHOTO_UPLOAD_FAILED("visit.photo-upload-failed"),
    VISIT_CLIENT_REQUEST_ID_CONFLICT("visit.client-request-id-conflict"),
    VISIT_PHOTO_NOT_FOUND("visit.photo-not-found"),
    VISIT_PHOTO_INVALID_FILE_TYPE("visit.photo-invalid-file-type"),
    VISIT_PHOTO_TOO_LARGE("visit.photo-too-large"),
    VISIT_PHOTO_LIMIT_REACHED("visit.photo-limit-reached"),
    VISIT_DIAGNOSTIC_ITEM_UNRESOLVED("visit.diagnostic-item-unresolved"),
    VISIT_DATE_OUTSIDE_CYCLE("visit.date-outside-cycle"),
    VISIT_FINISH_CHANGED("visit.finish-changed");

    private final String messageKey;
}
