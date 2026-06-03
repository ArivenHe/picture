package com.example.picturebed.controller;

import com.example.picturebed.dto.VoucherDisplaySettingResponse;
import com.example.picturebed.service.AdminAuthService;
import com.example.picturebed.service.AppSettingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/settings")
public class AdminSettingController {

    private final AppSettingService appSettingService;
    private final AdminAuthService adminAuthService;

    public AdminSettingController(AppSettingService appSettingService,
                                  AdminAuthService adminAuthService) {
        this.appSettingService = appSettingService;
        this.adminAuthService = adminAuthService;
    }

    @GetMapping("/voucher-display")
    public VoucherDisplaySettingResponse getVoucherDisplaySetting(
            @RequestHeader(AdminAuthService.ADMIN_PASSWORD_HEADER) String password) {
        adminAuthService.validatePassword(password);
        return new VoucherDisplaySettingResponse(appSettingService.isVoucherDisplayEnabled());
    }

    @PatchMapping("/voucher-display")
    public VoucherDisplaySettingResponse updateVoucherDisplaySetting(
            @RequestHeader(AdminAuthService.ADMIN_PASSWORD_HEADER) String password,
            @RequestBody Map<String, Boolean> payload) {
        adminAuthService.validatePassword(password);
        Boolean enabled = payload.get("enabled");
        if (enabled == null) {
            throw new IllegalArgumentException("缺少 enabled 参数");
        }
        return new VoucherDisplaySettingResponse(appSettingService.updateVoucherDisplayEnabled(enabled));
    }
}
