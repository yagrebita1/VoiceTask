package com.voicetask.app.audio;

import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Orchestrateur de dictée continue par segments (périmètre Habiba).
 *
 * <p>Principe : le micro enregistre en continu, l'audio est découpé en segments WAV,
 * puis chaque segment est transcrit via le serveur local (/transcribe). Les segments
 * sont enregistrés et transcrits en parallèle (file d'attente) pour ne pas perdre
 * la dictée pendant la transcription.</p>
 *
 * <p>Cette classe ne dépend pas de l'UI : l'écran (Akeh) pourra la brancher sur
 * des boutons/états d'affichage.</p>
 */
public final class SegmentedDictation {

    /** État simple exposé à l'UI. */
    public enum State { IDLE, RECORDING, STOPPING, FINISHED, ERROR }

    /** Callback des événements de dictée. Appelé depuis des threads de travail. */
    public interface Listener {
        /** Texte transcrit pour un segment (peut être vide si silence). */
        void onSegmentTranscript(String text, int segmentIndex, boolean mock);
        /** Erreur sur un segment ou sur le flux (la dictée peut s'arrêter). */
        void onError(Exception e);
        /** Changement d'état global. */
        void onStateChanged(State state);
    }

    private static final byte[] END_MARKER = new byte[0];

    private final WavSegmentRecorder recorder;
    private final Listener listener;
    private final BlockingQueue<byte[]> queue = new LinkedBlockingQueue<>();
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean fatalError = new AtomicBoolean(false);
    private final AtomicInteger segmentIndex = new AtomicInteger(0);
    private Thread recordThread;
    private Thread transcribeThread;
    private volatile String language = "fr";

    public SegmentedDictation(Listener listener) {
        this(new WavSegmentRecorder(), listener);
    }

    public SegmentedDictation(WavSegmentRecorder recorder, Listener listener) {
        if (recorder == null || listener == null) {
            throw new IllegalArgumentException("recorder/listener manquant.");
        }
        this.recorder = recorder;
        this.listener = listener;
    }

    /**
     * Démarre la dictée continue.
     * @param lang "fr" ou "en"
     */
    public synchronized void start(String lang) {
        if (running.get()) return;
        if (lang == null || (!lang.equals("fr") && !lang.equals("en"))) {
            listener.onError(new IOException("Langue invalide (fr ou en)."));
            listener.onStateChanged(State.ERROR);
            return;
        }
        this.language = lang;
        fatalError.set(false);
        running.set(true);
        segmentIndex.set(0);
        queue.clear();
        listener.onStateChanged(State.RECORDING);

        recordThread = new Thread(this::recordLoop, "voicetask-record");
        transcribeThread = new Thread(this::transcribeLoop, "voicetask-transcribe");
        recordThread.start();
        transcribeThread.start();
    }

    /** Demande l'arrêt : termine le segment en cours puis transcrit ce qui reste. */
    public synchronized void stop() {
        if (!running.get()) return;
        listener.onStateChanged(State.STOPPING);
        running.set(false);
        recorder.stop();
        // Le thread d'enregistrement poussera le marqueur de fin.
    }

    /** Arrêt immédiat et libération des ressources. */
    public synchronized void release() {
        running.set(false);
        recorder.stop();
        recorder.release();
        queue.clear();
        queue.offer(END_MARKER);
        interruptThread(recordThread);
        interruptThread(transcribeThread);
    }

    public boolean isRunning() {
        return running.get();
    }

    private void recordLoop() {
        try {
            recorder.start();
            while (running.get()) {
                byte[] wav = recorder.readNextSegment();
                if (wav != null && wav.length > 44) { // > header seul
                    queue.offer(wav);
                }
            }
            // Récupère un éventuel dernier segment après stop().
            byte[] last = recorder.readNextSegment();
            if (last != null && last.length > 44) {
                queue.offer(last);
            }
        } catch (Exception e) {
            running.set(false);
            fatalError.set(true);
            listener.onError(e);
            listener.onStateChanged(State.ERROR);
        } finally {
            try {
                recorder.release();
            } catch (Exception ignored) {
                // Ressource déjà libérée.
            }
            queue.offer(END_MARKER);
        }
    }

    private void transcribeLoop() {
        try {
            while (true) {
                byte[] segment = queue.take();
                if (segment == END_MARKER) {
                    break;
                }
                int index = segmentIndex.getAndIncrement();
                try {
                    TranscriptionClient.Result result =
                            TranscriptionClient.transcribe(segment, language);
                    listener.onSegmentTranscript(result.transcript, index, result.mock);
                } catch (Exception e) {
                    // Erreur sur un segment : on continue pour ne pas perdre les suivants.
                    listener.onError(e);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            // On ne publie FINISHED que si aucun arrêt fatal n'a déjà publié ERROR.
            if (!fatalError.get()) {
                listener.onStateChanged(State.FINISHED);
            }
        }
    }

    private static void interruptThread(Thread t) {
        if (t != null && t.isAlive()) {
            t.interrupt();
        }
    }
}
