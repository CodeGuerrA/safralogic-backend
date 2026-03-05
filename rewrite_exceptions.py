import os

base_path = "/home/carlos-garcia/safra-logic-backend/src/main/java/com/safralogic/backend/modules/user/application/exception/"

files = {
"AuthenticationException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class AuthenticationException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public AuthenticationException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.UNAUTHORIZED);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public AuthenticationException(String message, String email, Throwable cause) {
        super(UserErrorCode.AUTHENTICATION_FAILED.getMessageKey(), message, cause, HttpStatus.UNAUTHORIZED);
        this.userErrorCode = UserErrorCode.AUTHENTICATION_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public AuthenticationException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.UNAUTHORIZED);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public AuthenticationException(String message, String email) {
        super(UserErrorCode.AUTHENTICATION_FAILED.getMessageKey(), message, HttpStatus.UNAUTHORIZED);
        this.userErrorCode = UserErrorCode.AUTHENTICATION_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
""",

"InvalidRecoveryCodeException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class InvalidRecoveryCodeException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public InvalidRecoveryCodeException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public InvalidRecoveryCodeException(String message, String email, Throwable cause) {
        super(UserErrorCode.RECOVERY_CODE_INVALID.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.RECOVERY_CODE_INVALID;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public InvalidRecoveryCodeException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public InvalidRecoveryCodeException(String message, String email) {
        super(UserErrorCode.RECOVERY_CODE_INVALID.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.RECOVERY_CODE_INVALID;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
""",

"LogoutException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class LogoutException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public LogoutException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public LogoutException(String message, String email, Throwable cause) {
        super(UserErrorCode.LOGOUT_FAILED.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.LOGOUT_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public LogoutException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public LogoutException(String message, String email) {
        super(UserErrorCode.LOGOUT_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.LOGOUT_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
""",

"RoleAssignmentException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class RoleAssignmentException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public RoleAssignmentException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public RoleAssignmentException(String message, String email, Throwable cause) {
        super(UserErrorCode.ROLE_ASSIGNMENT_FAILED.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.ROLE_ASSIGNMENT_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public RoleAssignmentException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public RoleAssignmentException(String message, String email) {
        super(UserErrorCode.ROLE_ASSIGNMENT_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.ROLE_ASSIGNMENT_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
""",

"UserCreationException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserCreationException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return errorCode == UserErrorCode.EMAIL_ALREADY_EXISTS ? HttpStatus.CONFLICT : HttpStatus.BAD_REQUEST;
    }

    public UserCreationException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_CREATION_FAILED));
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }

    public UserCreationException(String message, String email) {
        super(UserErrorCode.USER_CREATION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_CREATION_FAILED));
        this.userErrorCode = UserErrorCode.USER_CREATION_FAILED;
        this.email = email;
        addMetadata(METADATA_EMAIL, email);
    }
}
""",

"UserGenerationException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserGenerationException extends BusinessException {

    private static final String METADATA_DETAILS = "details";
    private final UserErrorCode userErrorCode;
    private final String details;

    public UserGenerationException(UserErrorCode errorCode, String message, String details, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.details = details;
        if (details != null) {
            addMetadata(METADATA_DETAILS, details);
        }
    }

    public UserGenerationException(String message, String details, Throwable cause) {
        super(UserErrorCode.USER_GENERATION_FAILED.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_GENERATION_FAILED;
        this.details = details;
        if (details != null) {
            addMetadata(METADATA_DETAILS, details);
        }
    }

    public UserGenerationException(UserErrorCode errorCode, String message, String details) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.details = details;
        if (details != null) {
            addMetadata(METADATA_DETAILS, details);
        }
    }

    public UserGenerationException(String message, String details) {
        super(UserErrorCode.USER_GENERATION_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_GENERATION_FAILED;
        this.details = details;
        if (details != null) {
            addMetadata(METADATA_DETAILS, details);
        }
    }
}
""",

"UserNotFoundException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserNotFoundException extends BusinessException {

    private static final String METADATA_USER_ID = "userId";
    private static final String METADATA_EMAIL = "email";
    
    private final UserErrorCode userErrorCode;
    private final Long userId;
    private final String email;

    // Constructors for userId
    public UserNotFoundException(UserErrorCode errorCode, String message, Long userId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = errorCode;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserNotFoundException(String message, Long userId, Throwable cause) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserNotFoundException(UserErrorCode errorCode, String message, Long userId) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.userErrorCode = errorCode;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserNotFoundException(String message, Long userId) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    // Constructors for email
    public UserNotFoundException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = errorCode;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserNotFoundException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, cause, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserNotFoundException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.userErrorCode = errorCode;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserNotFoundException(String message, String email) {
        super(UserErrorCode.USER_NOT_FOUND.getMessageKey(), message, HttpStatus.NOT_FOUND);
        this.userErrorCode = UserErrorCode.USER_NOT_FOUND;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
""",

"UserDeleteException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserDeleteException extends BusinessException {

    private static final String METADATA_USER_ID = "userId";
    private static final String METADATA_EMAIL = "email";
    
    private final UserErrorCode userErrorCode;
    private final Long userId;
    private final String email;

    private static HttpStatus resolveStatus(UserErrorCode errorCode) {
        return errorCode == UserErrorCode.USER_NOT_FOUND ? HttpStatus.NOT_FOUND : HttpStatus.CONFLICT;
    }

    // Constructors for userId
    public UserDeleteException(UserErrorCode errorCode, String message, Long userId, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserDeleteException(String message, Long userId, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserDeleteException(UserErrorCode errorCode, String message, Long userId) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    public UserDeleteException(String message, Long userId) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.userId = userId;
        this.email = null;
        if (userId != null) addMetadata(METADATA_USER_ID, userId);
    }

    // Constructors for email
    public UserDeleteException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, cause, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, resolveStatus(errorCode));
        this.userErrorCode = errorCode;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserDeleteException(String message, String email) {
        super(UserErrorCode.USER_DELETION_FAILED.getMessageKey(), message, resolveStatus(UserErrorCode.USER_DELETION_FAILED));
        this.userErrorCode = UserErrorCode.USER_DELETION_FAILED;
        this.userId = null;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
""",

"UserPasswordChangeRequiredException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserPasswordChangeRequiredException extends BusinessException {

    private static final String METADATA_USERNAME = "username";
    private final UserErrorCode userErrorCode;
    private final String username;

    public UserPasswordChangeRequiredException(UserErrorCode errorCode, String message, String username, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = errorCode;
        this.username = username;
        if (username != null) addMetadata(METADATA_USERNAME, username);
    }

    public UserPasswordChangeRequiredException(String message, String username, Throwable cause) {
        super(UserErrorCode.MANDATORY_PASSWORD_CHANGE.getMessageKey(), message, cause, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = UserErrorCode.MANDATORY_PASSWORD_CHANGE;
        this.username = username;
        if (username != null) addMetadata(METADATA_USERNAME, username);
    }

    public UserPasswordChangeRequiredException(UserErrorCode errorCode, String message, String username) {
        super(errorCode.getMessageKey(), message, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = errorCode;
        this.username = username;
        if (username != null) addMetadata(METADATA_USERNAME, username);
    }

    public UserPasswordChangeRequiredException(String message, String username) {
        super(UserErrorCode.MANDATORY_PASSWORD_CHANGE.getMessageKey(), message, HttpStatus.PRECONDITION_REQUIRED);
        this.userErrorCode = UserErrorCode.MANDATORY_PASSWORD_CHANGE;
        this.username = username;
        if (username != null) addMetadata(METADATA_USERNAME, username);
    }
}
""",

"UserPasswordException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserPasswordException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public UserPasswordException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserPasswordException(String message, String email, Throwable cause) {
        super(UserErrorCode.INVALID_PASSWORD.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.INVALID_PASSWORD;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserPasswordException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserPasswordException(String message, String email) {
        super(UserErrorCode.INVALID_PASSWORD.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.INVALID_PASSWORD;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
""",

"UserUpdateException.java": """package com.safralogic.backend.modules.user.application.exception;

import org.springframework.http.HttpStatus;
import com.safralogic.backend.modules.user.domain.enums.UserErrorCode;
import com.safralogic.backend.shared.exception.BusinessException;
import lombok.Getter;

@Getter
public class UserUpdateException extends BusinessException {

    private static final String METADATA_EMAIL = "email";
    private final UserErrorCode userErrorCode;
    private final String email;

    public UserUpdateException(UserErrorCode errorCode, String message, String email, Throwable cause) {
        super(errorCode.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(String message, String email, Throwable cause) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, cause, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(UserErrorCode errorCode, String message, String email) {
        super(errorCode.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = errorCode;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }

    public UserUpdateException(String message, String email) {
        super(UserErrorCode.USER_UPDATE_FAILED.getMessageKey(), message, HttpStatus.BAD_REQUEST);
        this.userErrorCode = UserErrorCode.USER_UPDATE_FAILED;
        this.email = email;
        if (email != null) addMetadata(METADATA_EMAIL, email);
    }
}
"""
}

for filename, content in files.items():
    with open(os.path.join(base_path, filename), "w") as f:
        f.write(content)

