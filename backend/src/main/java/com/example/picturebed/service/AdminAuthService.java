package com.example.picturebed.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminAuthService {

    public static final String ADMIN_PASSWORD_HEADER = "X-Admin-Password";

    private final String adminPassword;

    public AdminAuthService(@Value("${app.admin.password:admin123456}") String adminPassword) {
        this.adminPassword = adminPassword;
    }

    public void validatePassword(String password) {
        if (!StringUtils.hasText(password) || !adminPassword.equals(password)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "后台密码错误");
        }
    }
}
