package com.voicetask.app.net;

import com.voicetask.app.BuildConfig;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public final class Api {
    private Api() {}
    // Appeler depuis un thread de travail, jamais depuis le thread UI.
    public static JSONObject post(String path, JSONObject body)
            throws Exception {
        if (!BuildConfig.DEBUG || BuildConfig.API_TOKEN.isEmpty())
            throw new IOException("Configurez vt.token (TP debug).");
        if (!path.equals("/transcribe") && !path.equals("/extract"))
            throw new IOException("Route inconnue.");
        URL url = new URL(BuildConfig.API_URL + path);
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(10000);
        c.setReadTimeout(90000);
        c.setRequestMethod("POST");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization",
            "Bearer " + BuildConfig.API_TOKEN);
        c.setDoOutput(true);
        byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
        try {
            try (OutputStream out = c.getOutputStream()) { out.write(data); }
            int code = c.getResponseCode();
            InputStream in = code == 200 ?
                c.getInputStream() : c.getErrorStream();
            if (in == null) throw new IOException("HTTP " + code);
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (InputStream stream = in) {
                byte[] bytes = new byte[4096];
                int n;
                while ((n = stream.read(bytes)) != -1) {
                    buffer.write(bytes, 0, n);
                    if (buffer.size() > 1000000)
                        throw new IOException("Réponse trop grande.");
                }
            }
            JSONObject result = new JSONObject(
                new String(buffer.toByteArray(), StandardCharsets.UTF_8));
            if (code != 200)
                throw new IOException(result.optString("error",
                    "HTTP " + code));
            return result;
        } finally { c.disconnect(); }
    }
}
