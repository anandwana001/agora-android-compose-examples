package io.agora.api.example.compose.utils;

import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.NonNull;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.net.UnknownHostException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * The type Token utils.
 */
public final class TokenUtils {
    private static final String TAG = "TokenGenerator";
    private static final String TOOLBOX_TOKEN_URL = "https://service.agora.io/toolbox-global/v1/token/generate";
    private final static OkHttpClient CLIENT;

    private TokenUtils() {

    }

    static {
        CLIENT = new OkHttpClient.Builder().build();
    }

    public static void genToken(String channelName, int uid, OnTokenGenCallback<String> onGetToken) {
        if (!AgoraConfig.hasAppCertificate() && !AgoraConfig.hasTokenServerUrl()) {
            onGetToken.onTokenGen("");
        } else {
            gen(AgoraConfig.getAppId(), AgoraConfig.getAppCertificate(), channelName, uid + "", ret -> {
                if (onGetToken != null) {
                    runOnUiThread(() -> {
                        onGetToken.onTokenGen(ret);
                    });
                }
            }, ret -> {
                Log.e(TAG, "for requesting token error.", ret);
                if (onGetToken != null) {
                    runOnUiThread(() -> {
                        onGetToken.onTokenGen(null);
                    });
                }
            });
        }
    }

    /**
     * Gen.
     *
     * @param channelName the channel name
     * @param uid         the uid
     * @param onGetToken  the on get token
     */
    public static void gen(String channelName, int uid, OnTokenGenCallback<String> onGetToken) {
        gen(AgoraConfig.getAppId(), AgoraConfig.getAppCertificate(), channelName, uid + "", ret -> {
            if (onGetToken != null) {
                runOnUiThread(() -> {
                    onGetToken.onTokenGen(ret);
                });
            }
        }, ret -> {
            Log.e(TAG, "for requesting token error.", ret);
            if (onGetToken != null) {
                runOnUiThread(() -> {
                    onGetToken.onTokenGen(null);
                });
            }
        });
    }

    private static void runOnUiThread(@NonNull Runnable runnable) {
        if (Thread.currentThread() == Looper.getMainLooper().getThread()) {
            runnable.run();
        } else {
            new Handler(Looper.getMainLooper()).post(runnable);
        }
    }

    private static void gen(String appId, String certificate, String channelName, String uid, OnTokenGenCallback<String> onGetToken, OnTokenGenCallback<Exception> onError) {
        boolean useConfiguredTokenServer = AgoraConfig.hasTokenServerUrl();
        if (TextUtils.isEmpty(appId) || TextUtils.isEmpty(uid) || (!useConfiguredTokenServer && TextUtils.isEmpty(certificate))) {
            if (onError != null) {
                onError.onTokenGen(new IllegalArgumentException("appId=" + mask(appId)
                        + ", tokenServerConfigured=" + useConfiguredTokenServer
                        + ", certificateConfigured=" + !TextUtils.isEmpty(certificate)
                        + ", uid=" + uid));
            }
            return;
        }
        String endpoint = useConfiguredTokenServer ? AgoraConfig.getTokenServerUrl() : TOOLBOX_TOKEN_URL;
        JSONObject postBody = new JSONObject();
        try {
            postBody.put("appId", appId);
            if (!useConfiguredTokenServer) {
                postBody.put("appCertificate", certificate);
            }
            if (!TextUtils.isEmpty(channelName)) {
                postBody.put("channelName", channelName);
            }
            postBody.put("expire", 900); // s
            postBody.put("src", "Android");
            postBody.put("ts", System.currentTimeMillis() + "");
            postBody.put("type", 1);
            postBody.put("tokenType", "rtc");
            postBody.put("uid", uid);
        } catch (JSONException e) {
            if (onError != null) {
                onError.onTokenGen(e);
            }
            return;
        }
        Log.d(
                TAG,
                "Requesting token: appId=" + mask(appId)
                        + ", type=rtc"
                        + ", uid=" + uid
                        + ", channelName=" + (TextUtils.isEmpty(channelName) ? "<none>" : channelName)
                        + ", tokenServer=" + sanitizeUrl(endpoint)
                        + ", certificateConfigured=" + !TextUtils.isEmpty(certificate)
        );

        Request request = new Request.Builder()
                .url(endpoint)
                .addHeader("Content-Type", "application/json")
                .post(RequestBody.create(postBody.toString(), null))
                .build();
        CLIENT.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                String message = e instanceof UnknownHostException
                        ? "Token request DNS failure. Check emulator internet/DNS for " + sanitizeUrl(endpoint) + ": " + e.getMessage()
                        : "Token request network failure: " + e.getMessage();
                Log.e(TAG, message, e);
                if (onError != null) {
                    onError.onTokenGen(new IOException(message, e));
                }
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                ResponseBody body = response.body();
                if (body != null) {
                    try {
                        String bodyString = body.string();
                        JSONObject jsonObject = new JSONObject(bodyString);
                        String token = extractToken(jsonObject);
                        if (!TextUtils.isEmpty(token) && onGetToken != null) {
                            Log.d(TAG, "Token request succeeded: httpCode=" + response.code() + ", type=rtc, uid=" + uid);
                            onGetToken.onTokenGen(token);
                        } else if (onError != null) {
                            String sanitizedBody = sanitizeTokenResponse(bodyString);
                            Log.e(TAG, "Token response missing token: httpCode=" + response.code() + ", body=" + sanitizedBody);
                            onError.onTokenGen(new IllegalStateException("Token response " + response.code() + ": " + sanitizedBody));
                        }
                    } catch (Exception e) {
                        Log.e(TAG, "Token response parse failure: httpCode=" + response.code(), e);
                        if (onError != null) {
                            onError.onTokenGen(e);
                        }
                    }
                }
            }
        });
    }

    private static String extractToken(JSONObject jsonObject) {
        String token = jsonObject.optString("token", "");
        if (!TextUtils.isEmpty(token)) {
            return token;
        }
        token = jsonObject.optString("rtcToken", "");
        if (!TextUtils.isEmpty(token)) {
            return token;
        }
        JSONObject data = jsonObject.optJSONObject("data");
        if (data == null) {
            return "";
        }
        token = data.optString("token", "");
        if (!TextUtils.isEmpty(token)) {
            return token;
        }
        return data.optString("rtcToken", "");
    }

    private static String mask(String value) {
        if (TextUtils.isEmpty(value)) {
            return "<empty>";
        }
        if (value.length() <= 8) {
            return "****";
        }
        return value.substring(0, 4) + "..." + value.substring(value.length() - 4);
    }

    private static String sanitizeTokenResponse(String bodyString) {
        try {
            JSONObject jsonObject = new JSONObject(bodyString);
            if (jsonObject.has("token")) {
                jsonObject.put("token", "***");
            }
            if (jsonObject.has("rtcToken")) {
                jsonObject.put("rtcToken", "***");
            }
            JSONObject data = jsonObject.optJSONObject("data");
            if (data != null && data.has("token")) {
                data.put("token", "***");
            }
            if (data != null && data.has("rtcToken")) {
                data.put("rtcToken", "***");
            }
            return jsonObject.toString();
        } catch (Exception e) {
            return bodyString
                    .replaceAll("\"token\"\\s*:\\s*\"[^\"]*\"", "\"token\":\"***\"")
                    .replaceAll("\"rtcToken\"\\s*:\\s*\"[^\"]*\"", "\"rtcToken\":\"***\"");
        }
    }

    private static String sanitizeUrl(String url) {
        HttpUrl parsed = HttpUrl.parse(url);
        if (parsed == null) {
            return "<invalid>";
        }
        String host = parsed.host();
        int port = parsed.port();
        boolean defaultPort = (parsed.isHttps() && port == 443) || (!parsed.isHttps() && port == 80);
        return parsed.scheme() + "://" + host + (defaultPort ? "" : ":" + port);
    }

    /**
     * The interface On token gen callback.
     *
     * @param <T> the type parameter
     */
    public interface OnTokenGenCallback<T> {
        /**
         * On token gen.
         *
         * @param token the token
         */
        void onTokenGen(T token);
    }

}
