package com.trinhminhvi.techshop.features.user.controller;

import org.springframework.core.MethodParameter;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.bind.support.WebDataBinderFactory;

import com.trinhminhvi.techshop.security.CustomUserDetails;

/** Supplies a fixed user for standalone controller tests. */
final class ControllerTestPrincipalResolver implements HandlerMethodArgumentResolver {
    private final CustomUserDetails user;

    ControllerTestPrincipalResolver(CustomUserDetails user) {
        this.user = user;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(CustomUserDetails.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
            NativeWebRequest request, WebDataBinderFactory binderFactory) {
        return user;
    }
}
