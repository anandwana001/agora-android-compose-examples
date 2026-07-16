package io.agora.api.example.compose.utils;

import android.text.TextUtils;

import io.agora.api.example.compose.BuildConfig;

public final class AgoraConfig {
    private AgoraConfig() {
    }

    public static String getAppId() {
        return BuildConfig.AGORA_APP_ID;
    }

    public static String getAppCertificate() {
        return BuildConfig.AGORA_APP_CERT;
    }

    public static String getTokenServerUrl() {
        return BuildConfig.AGORA_TOKEN_SERVER_URL;
    }

    public static String getChatAppKey() {
        return BuildConfig.AGORA_CHAT_APP_KEY;
    }

    public static boolean hasAppCertificate() {
        return !TextUtils.isEmpty(getAppCertificate());
    }

    public static boolean hasTokenServerUrl() {
        return !TextUtils.isEmpty(getTokenServerUrl());
    }

    public static boolean hasChatAppKey() {
        return !TextUtils.isEmpty(getChatAppKey());
    }
}
