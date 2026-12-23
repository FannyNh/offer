package com.thirdmoira.offer_backend.api.security;

import com.thirdmoira.offer_backend.data.exceptions.UnauthorizedException;
import com.thirdmoira.offer_backend.domain.UserService;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class AuthenticatedUser {
    private AuthenticatedUser() {
    }

    public static Long id(UserService userService) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken
                || !(authentication.getPrincipal() instanceof String uid) || uid.isBlank()) {
            throw new UnauthorizedException("Authentication required");
        }
        return userService.getUserByUid(uid).getUserId();
    }
}
