package com.voicetask.app.model;

public final class Prefs {
    public final int accent, textSize, advance;
    public final String theme, language;
    public final boolean sound, keepTranscript;
    public Prefs(int accent, String theme, int textSize, int advance,
                 boolean sound, String language, boolean keepTranscript) {
        this.accent = accent;
        this.theme = theme;
        this.textSize = textSize;
        this.advance = advance;
        this.sound = sound;
        this.language = language;
        this.keepTranscript = keepTranscript;
    }
    public static Prefs defaults() {
        return new Prefs(0xff2563eb, "Système", 0, 0, true, "fr", true);
    }
}
