package com.voicetask.app.audio;

import com.voicetask.app.net.Api;

import org.json.JSONObject;

import java.io.IOException;
import java.util.Base64;

/**
 * Client de transcription d'un segment audio (périmètre Habiba).
 *
 * <p>Envoie un segment WAV au serveur local (/transcribe) et retourne le texte.
 * Appeler depuis un thread de travail, jamais depuis le thread UI.</p>
 */
public final class TranscriptionClient {

    /** Résultat de transcription d'un segment. */
    public static final class Result {
        public final String transcript;
        public final boolean mock;

        public Result(String transcript, boolean mock) {
            this.transcript = transcript;
            this.mock = mock;
        }
    }

    private TranscriptionClient() {}

    /**
     * Transcrit un segment audio WAV.
     *
     * @param wavBytes segment audio au format WAV PCM 16-bit mono
     * @param language code langue ("fr" ou "en")
     * @return texte transcrit (peut être vide si silence)
     * @throws Exception en cas d'erreur réseau/serveur/validation
     */
    public static Result transcribe(byte[] wavBytes, String language) throws Exception {
        if (wavBytes == null || wavBytes.length == 0) {
            throw new IOException("Segment audio vide.");
        }
        if (language == null || (!language.equals("fr") && !language.equals("en"))) {
            throw new IOException("Langue invalide (fr ou en).");
        }
        // Garde-fou local : le serveur refuse > 1.4 Mo de JSON.
        // Base64 augmente la taille d'environ 33%.
        if (wavBytes.length > 900000) {
            throw new IOException("Segment audio trop grand pour la transcription.");
        }

        String audioBase64 = Base64.getEncoder().encodeToString(wavBytes);
        JSONObject body = new JSONObject();
        body.put("audioBase64", audioBase64);
        body.put("mimeType", "audio/wav");
        body.put("language", language);

        JSONObject reply = Api.post("/transcribe", body);
        String transcript = reply.optString("transcript", "").trim();
        boolean mock = reply.optBoolean("mock", false);
        return new Result(transcript, mock);
    }
}
