# Panchangam Home-Screen Widget & Notification Architecture

## 1. Panchangam Home-Screen Widget (`PanchangWidgetProvider`)

### Integrated Components
- **Provider:** `com.example.widget.PanchangWidgetProvider` declared in `AndroidManifest.xml` (`APPWIDGET_UPDATE`, `ACTION_WIDGET_REFRESH`, `DATE_CHANGED`, `TIME_CHANGED`, `TIMEZONE_CHANGED`, `MY_PACKAGE_REPLACED`).
- **Metadata & Layout:** `app/src/main/res/xml/panchang_widget_info.xml` (`updatePeriodMillis = 1800000`, `resizeMode = horizontal|vertical`), `app/src/main/res/layout/widget_panchang.xml`, `widget_bg.xml`, `ic_widget_refresh.xml`.
- **Data & Offline Fallback (`WidgetUpdater.kt`):**
  - Displays current date, selected city, Vaaram, Tithi + end time, Nakshatram + end time, Rahu Kalam, Sunrise & Sunset, and Festival badge.
  - Respects user language (`Language.TELUGU` / `Language.ENGLISH`) and selected city from `UserPreferencesRepository`.
  - If stored JSON in `CapacitorStorage` (`widget_panchang`) is missing, malformed, belongs to a past date, or mismatches the user's current language/city, `PanchangWidgetProvider.resolveTodayJson` immediately computes fresh data offline via `AstronomyEngine` and `FestivalCalendar` without needing the main app UI to be open.
  - Updates every active `appWidgetId` independently for multi-instance support.
  - Tapping the widget card opens `MainActivity` with `DEST_PANCHANG`; tapping `@id/widget_refresh_btn` broadcasts `ACTION_WIDGET_REFRESH`.

### Refresh & Battery Strategy
- `WidgetRefreshScheduler` (`WidgetRefreshWorker.kt`) schedules:
  1. A midnight `OneTimeWorkRequest` (00:01 local time) that recomputes Panchangam and chains the next midnight update.
  2. A 6-hour `PeriodicWorkRequest` backup in case Doze delays midnight execution.
- Workers are only active when `WidgetUpdater.hasPlacedWidgets(context)` is true and are automatically cancelled in `onDisabled`.

### Platform Scheduling Caveats
- Android Doze and aggressive OEM battery savers (Xiaomi MIUI, Oppo ColorOS, Vivo FuntouchOS, Samsung Sleeping Apps) may defer WorkManager jobs and `updatePeriodMillis` broadcasts while the device screen is off; widgets catch up automatically upon wake, unlock, manual refresh, or `DATE_CHANGED`/`TIMEZONE_CHANGED`.

---

## 2. Notification System

### Channels & Deep Links (`LocalNotificationScheduler.kt`)
| Notification | Channel ID | Importance | Tap Destination Extra | Worker / Scheduler |
| --- | --- | --- | --- | --- |
| Daily Morning Panchangam & Horoscope | `shubhodaya_panchang_channel` | `DEFAULT` | `DEST_PANCHANG` / action `DEST_HOROSCOPE` | `DailyMorningReminderWorker` / `DailyMorningReminderScheduler` |
| Rahu Kalam (15 min before) | `shubhodaya_rahu_channel` | `HIGH` | `DEST_PANCHANG` | `RahuKalamReminderWorker` / `RahuKalamReminderScheduler` |
| Major Festival Eve (18:30) | `shubhodaya_festivals_channel` | `DEFAULT` | `DEST_FESTIVALS` | `FestivalReminderWorker` / `FestivalReminderScheduler` |
| Grahanam (1 day & 1 hour prior) | `eclipse_reminders` | `DEFAULT` | `DEST_GRAHANAM` | `EclipseReminders` (`AlarmManager.setAndAllowWhileIdle`) |

### Reliability & Deduplication
- **Per-Day Deduplication:** `DailyMorningReminderWorker`, `RahuKalamReminderWorker`, and `FestivalReminderWorker` store their last-posted date key in `shubhodaya_work_scheduler` SharedPreferences so retries or manual resyncs never post duplicate alerts for the same day.
- **Boot & Time Recovery (`BootAndTimeChangeReceiver.kt`):** Listens for `BOOT_COMPLETED`, `TIMEZONE_CHANGED`, `TIME_SET`, `DATE_CHANGED`, and `MY_PACKAGE_REPLACED` to re-synchronize all WorkManager jobs, AlarmManager eclipse alerts, and placed widgets.
- **Play Policy Permission Compliance:**
  - Uses `WorkManager` + `AlarmManager.setAndAllowWhileIdle` instead of `SCHEDULE_EXACT_ALARM` (avoiding Play Store exact-alarm policy restrictions).
  - Requests `POST_NOTIFICATIONS` contextually on Android 13+ after onboarding completion and when toggling notification switches in Settings (`MoreSubScreens.kt`).
