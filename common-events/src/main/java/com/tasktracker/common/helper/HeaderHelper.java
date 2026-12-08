package com.tasktracker.common.helper;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.Cookie;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;

@Component
public class HeaderHelper {

    @Value("${jwt.cookie-name}")
    public String cookieName;

    public String extractJwt(HttpServletRequest request) {
        if (request.getCookies() == null) {
            throw new IllegalStateException("No cookies");
        }
        return Arrays.stream(request.getCookies())
                .filter(c -> cookieName.equals(c.getName()))
                .map(Cookie::getValue)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("JWT cookie missing"));
    }
}
