package com.voicetask.app.parser;

import com.voicetask.app.model.Task;
import com.voicetask.app.net.Api;
import org.json.JSONArray;
import org.json.JSONObject;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

public final class Extractor {
    public static final class Result {
        public final List<Task> tasks;
        public final boolean mock;

        Result(List<Task> tasks, boolean mock) {
            this.tasks = tasks;
            this.mock = mock;
        }
    }

    // Le contrôleur appelle cette méthode dans un thread de travail.
    public static Result extract(String transcript, String language,
                                 ZonedDateTime reference) throws Exception {
        JSONObject request = new JSONObject();
        request.put("transcript", transcript);
        request.put("language", language);
        request.put("reference", reference.toOffsetDateTime().toString());
        request.put("zone", reference.getZone().getId());

        JSONObject reply = Api.post("/extract", request);
        JSONArray array = reply.getJSONArray("tasks");
        if (array.length() > 20) {
            throw new IllegalArgumentException(
                    "Trop de propositions: divisez la dictée en deux."
            );
        }

        List<Task> tasks = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject obj = array.getJSONObject(i);
            String date = obj.optString("date", "");
            String time = obj.optString("time", "");
            tasks.add(new Task(
                    0,
                    obj.getString("title"),
                    date,
                    time,
                    transcript,
                    !date.isEmpty() && !time.isEmpty(),
                    false
            ));
        }

        return new Result(tasks, reply.optBoolean("mock"));
    }
}
