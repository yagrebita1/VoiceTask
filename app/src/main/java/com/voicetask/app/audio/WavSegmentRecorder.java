package com.voicetask.app.audio;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Enregistreur audio pour la dictée continue par segments (périmètre Habiba).
 *
 * <p>Format produit : WAV PCM 16 bits, mono, 16 kHz. Ce format est simple,
 * sans perte et compatible avec une transcription côté serveur.</p>
 *
 * <p>Usage typique (thread de travail, jamais UI) :
 * <pre>
 *   recorder.start();
 *   while (recorder.isRecording()) {
 *       byte[] wavSegment = recorder.readNextSegment();
 *       // envoyer wavSegment à la transcription
 *   }
 *   recorder.release();
 * </pre>
 * </p>
 */
public final class WavSegmentRecorder {
    /** Fréquence d'échantillonnage (Hz) adaptée à la voix. */
    public static final int SAMPLE_RATE_HZ = 16000;
    /** Durée par défaut d'un segment : 15 s (reste sous la limite JSON serveur après base64). */
    public static final int DEFAULT_SEGMENT_SECONDS = 15;
    /** Limite de sécurité pour éviter un segment trop gros. */
    public static final int MAX_SEGMENT_SECONDS = 20;

    private static final int CHANNEL = AudioFormat.CHANNEL_IN_MONO;
    private static final int ENCODING = AudioFormat.ENCODING_PCM_16BIT;
    private static final short BITS_PER_SAMPLE = 16;
    private static final short CHANNELS = 1;

    private final int segmentSeconds;
    private final int bufferSize;
    private AudioRecord audioRecord;
    private volatile boolean recording;

    public WavSegmentRecorder() {
        this(DEFAULT_SEGMENT_SECONDS);
    }

    public WavSegmentRecorder(int segmentSeconds) {
        if (segmentSeconds <= 0 || segmentSeconds > MAX_SEGMENT_SECONDS) {
            throw new IllegalArgumentException(
                    "Durée de segment invalide (1.." + MAX_SEGMENT_SECONDS + " s).");
        }
        this.segmentSeconds = segmentSeconds;
        int min = AudioRecord.getMinBufferSize(SAMPLE_RATE_HZ, CHANNEL, ENCODING);
        // Tampon confortable : au moins 1 seconde, ou le minimum système.
        this.bufferSize = Math.max(min, SAMPLE_RATE_HZ * 2);
    }

    /**
     * Démarre la capture micro.
     * @throws IOException si le micro est indisponible ou la permission refusée.
     */
    public synchronized void start() throws IOException {
        if (recording) return;
        int min = AudioRecord.getMinBufferSize(SAMPLE_RATE_HZ, CHANNEL, ENCODING);
        if (min == AudioRecord.ERROR_BAD_VALUE || min == AudioRecord.ERROR) {
            throw new IOException("Configuration audio non supportée sur cet appareil.");
        }
        try {
            audioRecord = new AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE_HZ,
                    CHANNEL,
                    ENCODING,
                    Math.max(bufferSize, min));
        } catch (SecurityException e) {
            throw new IOException("Permission RECORD_AUDIO manquante.", e);
        }
        if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
            releaseRecorder();
            throw new IOException("Impossible d'initialiser le micro.");
        }
        try {
            audioRecord.startRecording();
        } catch (SecurityException e) {
            releaseRecorder();
            throw new IOException("Permission RECORD_AUDIO manquante.", e);
        }
        if (audioRecord.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
            releaseRecorder();
            throw new IOException("Le micro n'a pas démarré.");
        }
        recording = true;
    }

    /**
     * Lit un segment WAV complet (durée configurée) ou ce qui est disponible
     * après {@link #stop()}. Bloquant.
     *
     * @return tableau WAV (header + PCM), ou {@code null} si l'enregistrement
     *         est arrêté et qu'aucune donnée utile n'a été capturée.
     * @throws IOException en cas d'erreur de lecture.
     */
    public byte[] readNextSegment() throws IOException {
        AudioRecord record;
        synchronized (this) {
            record = audioRecord;
        }
        if (record == null) {
            throw new IOException("L'enregistreur n'est pas démarré.");
        }

        int targetBytes = SAMPLE_RATE_HZ * segmentSeconds * (BITS_PER_SAMPLE / 8) * CHANNELS;
        ByteArrayOutputStream pcm = new ByteArrayOutputStream(targetBytes);
        byte[] buffer = new byte[Math.min(bufferSize, 4096)];
        int total = 0;

        while (total < targetBytes && recording) {
            int toRead = Math.min(buffer.length, targetBytes - total);
            int read;
            try {
                read = record.read(buffer, 0, toRead);
            } catch (SecurityException e) {
                throw new IOException("Permission RECORD_AUDIO manquante.", e);
            }
            if (read < 0) {
                throw new IOException("Erreur de lecture audio (code " + read + ").");
            }
            if (read > 0) {
                pcm.write(buffer, 0, read);
                total += read;
            }
        }

        // Si on a stoppé pendant la lecture, vider ce qui reste dans le tampon.
        if (!recording) {
            drainRemaining(record, pcm, buffer);
        }

        byte[] pcmData = pcm.toByteArray();
        if (pcmData.length == 0) {
            return null;
        }
        return wrapAsWav(pcmData);
    }

    private void drainRemaining(AudioRecord record, ByteArrayOutputStream pcm, byte[] buffer) {
        try {
            for (int i = 0; i < 8; i++) { // lecture bornée pour éviter une boucle infinie
                int read = record.read(buffer, 0, buffer.length);
                if (read <= 0) break;
                pcm.write(buffer, 0, read);
            }
        } catch (Exception ignored) {
            // On garde ce qui a déjà été capturé.
        }
    }

    /** Demande l'arrêt après le segment en cours (la lecture se termine proprement). */
    public void stop() {
        recording = false;
        AudioRecord record;
        synchronized (this) {
            record = audioRecord;
        }
        if (record != null) {
            try {
                if (record.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                    record.stop();
                }
            } catch (IllegalStateException ignored) {
                // Arrêt déjà effectué.
            }
        }
    }

    /** Arrête et libère les ressources natives. À appeler quand la dictée est finie. */
    public synchronized void release() {
        recording = false;
        releaseRecorder();
    }

    private void releaseRecorder() {
        if (audioRecord != null) {
            try {
                if (audioRecord.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop();
                }
            } catch (Exception ignored) {
                // Rien à faire.
            }
            try {
                audioRecord.release();
            } catch (Exception ignored) {
                // Rien à faire.
            }
            audioRecord = null;
        }
    }

    public boolean isRecording() {
        return recording;
    }

    public int getSegmentSeconds() {
        return segmentSeconds;
    }

    /**
     * Construit un fichier WAV (RIFF) à partir de PCM brut 16-bit mono 16 kHz.
     * Méthode statique utilitaire pour faciliter les tests.
     */
    public static byte[] wrapAsWav(byte[] pcmData) {
        if (pcmData == null) throw new IllegalArgumentException("pcmData manquant.");
        int dataSize = pcmData.length;
        int byteRate = SAMPLE_RATE_HZ * CHANNELS * (BITS_PER_SAMPLE / 8);
        int blockAlign = CHANNELS * (BITS_PER_SAMPLE / 8);
        int chunkSize = 36 + dataSize;

        byte[] wav = new byte[44 + dataSize];
        // RIFF header
        writeAscii(wav, 0, "RIFF");
        writeIntLE(wav, 4, chunkSize);
        writeAscii(wav, 8, "WAVE");
        // fmt chunk
        writeAscii(wav, 12, "fmt ");
        writeIntLE(wav, 16, 16); // PCM fmt chunk size
        writeShortLE(wav, 20, (short) 1); // PCM format
        writeShortLE(wav, 22, CHANNELS);
        writeIntLE(wav, 24, SAMPLE_RATE_HZ);
        writeIntLE(wav, 28, byteRate);
        writeShortLE(wav, 32, (short) blockAlign);
        writeShortLE(wav, 34, BITS_PER_SAMPLE);
        // data chunk
        writeAscii(wav, 36, "data");
        writeIntLE(wav, 40, dataSize);
        System.arraycopy(pcmData, 0, wav, 44, dataSize);
        return wav;
    }

    private static void writeAscii(byte[] out, int offset, String value) {
        for (int i = 0; i < value.length(); i++) {
            out[offset + i] = (byte) value.charAt(i);
        }
    }

    private static void writeIntLE(byte[] out, int offset, int value) {
        out[offset] = (byte) (value & 0xff);
        out[offset + 1] = (byte) ((value >> 8) & 0xff);
        out[offset + 2] = (byte) ((value >> 16) & 0xff);
        out[offset + 3] = (byte) ((value >> 24) & 0xff);
    }

    private static void writeShortLE(byte[] out, int offset, short value) {
        out[offset] = (byte) (value & 0xff);
        out[offset + 1] = (byte) ((value >> 8) & 0xff);
    }
}
