package com.example.picturebed.controller;

import com.example.picturebed.dto.VoucherDisplaySettingResponse;
import com.example.picturebed.service.AppSettingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings")
public class PublicSettingController {

    private final AppSettingService appSettingService;

    public PublicSettingController(AppSettingService appSettingService) {
        this.appSettingService = appSettingService;
    }

    @GetMapping("/voucher-display")
    public VoucherDisplaySettingResponse getVoucherDisplaySetting() {
        return new VoucherDisplaySettingResponse(appSettingService.isVoucherDisplayEnabled());
    }
}
