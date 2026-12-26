package mm.expenses.manager.common.web.exception.security;

import lombok.Getter;

public class UnknownGrantedAuthorityException extends ApiForbiddenException {

    @Getter
    private final String permission;

    public UnknownGrantedAuthorityException(final String permission) {
        super(SecurityExceptionMessage.UNKNOWN_PERMISSION.withParameters(permission));

        this.permission = permission;
    }

    public UnknownGrantedAuthorityException(final String permission, final Throwable cause) {
        super(SecurityExceptionMessage.UNKNOWN_PERMISSION.withParameters(permission), cause);

        this.permission = permission;
    }

}
