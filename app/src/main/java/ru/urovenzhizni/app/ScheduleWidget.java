package ru.urovenzhizni.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Home screen widget: today's schedule, the current block is marked. */
public class ScheduleWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        refresh(c);
    }

    static void refresh(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, ScheduleWidget.class));
        if (ids.length == 0) return;

        Calendar cal = Calendar.getInstance();
        int day = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1;
        String now = String.format(Locale.US, "%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE));

        List<JSONObject> list = new ArrayList<>();
        try {
            JSONArray a = new JSONObject(Store.read(c, Store.CORE)).getJSONArray("schedule");
            for (int i = 0; i < a.length(); i++) {
                JSONObject b = a.getJSONObject(i);
                JSONArray days = b.getJSONArray("days");
                for (int j = 0; j < days.length(); j++) if (days.getInt(j) == day) list.add(b);
            }
        } catch (Exception ignored) {
            // no data yet
        }
        list.sort((x, y) -> x.optString("start").compareTo(y.optString("start")));

        StringBuilder text = new StringBuilder("Расписание на сегодня");
        String next = "24:00";
        int shown = 0;
        for (JSONObject b : list) {
            String start = b.optString("start"), end = b.optString("end");
            if (end.compareTo(start) <= 0) end = "24:00";
            if (start.compareTo(now) > 0 && start.compareTo(next) < 0) next = start;
            if (end.compareTo(now) > 0 && end.compareTo(next) < 0) next = end;
            if (end.compareTo(now) <= 0) continue;
            text.append('\n').append(start.compareTo(now) <= 0 ? "▶ " : "    ")
                    .append(start).append("  ").append(b.optString("title"));
            shown++;
        }
        if (shown == 0) text.append('\n').append(list.isEmpty() ? "Пока пусто" : "На сегодня всё");

        RemoteViews views = new RemoteViews(c.getPackageName(), R.layout.schedule_widget);
        views.setTextViewText(R.id.text, text);
        views.setOnClickPendingIntent(R.id.text, PendingIntent.getActivity(c, 2,
                new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        m.updateAppWidget(ids, views);

        // redraw at the next block boundary (or at midnight)
        cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(next.substring(0, 2)));
        cal.set(Calendar.MINUTE, Integer.parseInt(next.substring(3)));
        cal.set(Calendar.SECOND, 5);
        Intent i = new Intent(c, ScheduleWidget.class)
                .setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids);
        c.getSystemService(AlarmManager.class).set(AlarmManager.RTC, cal.getTimeInMillis(),
                PendingIntent.getBroadcast(c, 3, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
    }
}
