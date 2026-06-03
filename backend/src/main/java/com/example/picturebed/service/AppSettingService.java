package com.example.picturebed.service;

import com.example.picturebed.entity.AppSetting;
import com.example.picturebed.repository.AppSettingRepository;
import org.springframework.stereotype.Service;

@Service
public class AppSettingService {

    private static final String VOUCHER_DISPLAY_KEY = "voucher_display_enabled";

    private final AppSettingRepository appSettingRepository;

    public AppSettingService(AppSettingRepository appSettingRepository) {
        this.appSettingRepository = appSettingRepository;
    }

    public boolean isVoucherDisplayEnabled() {
        return appSettingRepository.findById(VOUCHER_DISPLAY_KEY)
                .map(setting -> Boolean.parseBoolean(setting.getSettingValue()))
                .orElse(true);
    }

    public boolean updateVoucherDisplayEnabled(boolean enabled) {
        AppSetting appSetting = appSettingRepository.findById(VOUCHER_DISPLAY_KEY)
                .orElseGet(AppSetting::new);
        appSetting.setSettingKey(VOUCHER_DISPLAY_KEY);
        appSetting.setSettingValue(Boolean.toString(enabled));
        return appSettingRepository.save(appSetting).getSettingValue().equals("true");
    }
}
