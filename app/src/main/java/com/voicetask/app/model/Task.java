package com.voicetask.app.model;

import java.time.*;
import java.util.Objects;

public final class Task {
    public final long id;
    public final String title, date, time, transcript;
    public final boolean reminder, done;
    public Task(long id, String title, String date, String time,
                String transcript, boolean reminder, boolean done) {
        this.id = id;
        this.title = Objects.requireNonNull(title).trim();
        this.date = Objects.requireNonNull(date).trim();
        this.time = Objects.requireNonNull(time).trim();
        this.transcript = Objects.requireNonNull(transcript);
        this.reminder = reminder;
        this.done = done;
    }
    public static Task empty() {
        return new Task(0, "", "", "", "", false, false);
    }
    public Task withId(long value) {
        return new Task(value, title, date, time, transcript, reminder, done);
    }
    public Task withDone(boolean value) {
        return new Task(id, title, date, time, transcript, reminder, value);
    }
    public String error() {
        if (title.isEmpty() || title.length() > 120)
            return "Titre obligatoire (120 caractères maximum).";
        if (transcript.length() > 60000) return "Transcription trop longue.";
        try {
            if (!date.isEmpty()) {
                if (!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))
                    return "Date : AAAA-MM-JJ.";
                LocalDate.parse(date);
            }
            if (!time.isEmpty()) {
                if (date.isEmpty()) return "Choisissez aussi une date.";
                if (!time.matches("[0-9]{2}:[0-9]{2}"))
                    return "Heure : HH:mm.";
                LocalTime.parse(time);
            }
        } catch (DateTimeException e) { return "Date ou heure invalide."; }
        if (reminder && (date.isEmpty() || time.isEmpty()))
            return "Le rappel exige une date et une heure.";
        return null;
    }
    public long dueAt() {
        if (date.isEmpty() || time.isEmpty()) return 0;
        return LocalDateTime.of(LocalDate.parse(date), LocalTime.parse(time))
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
