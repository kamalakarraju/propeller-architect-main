package com.corplearning.common;

import javax.servlet.http.HttpServletRequest;

public final class RequestContext {

    private RequestContext() {}

    public static UserRole role(HttpServletRequest request) {
        Object role = request.getAttribute("userRole");
        return role instanceof UserRole ? (UserRole) role : null;
    }

    public static String oauthSubject(HttpServletRequest request) {
        Object subject = request.getAttribute("oauthSubject");
        return subject != null ? subject.toString() : null;
    }

    public static String employeeNumber(HttpServletRequest request) {
        Object num = request.getAttribute("employeeNumber");
        return num != null ? num.toString() : null;
    }
}
