# Shubhodayam — Phase 4C Data Storage & Privacy

## Storage Architecture (Strict Local-Only)

All Phase 4C user records are stored strictly on-device in private `SharedPreferences` (`Context.MODE_PRIVATE`) with `schemaVersion = 1`:

| Preferences File | Repository | Contents |
| :--- | :--- | :--- |
| `shubhodaya_family_profiles_prefs` | `FamilyAndEventsRepository` | Family member profiles (display name, relationship, optional birth date/time/city, manual Rasi/Nakshatra IDs, optional language/notes, reminder toggle) |
| `shubhodaya_personal_events_prefs` | `FamilyAndEventsRepository` | Personal events (title, category, date, optional HH:mm time, recurrence type, linked profile ID, advance offset days, reminder toggle, notes) |
| `shubhodaya_reminder_center_prefs` | `ReminderCenterRepository` | Individually subscribed festival base IDs, personal event reminder toggle/time, widget privacy opt-in (`showUpcomingEventOnWidget`, default `false`), bounded delivery history (`max = 30`) |
| `shubhodaya_dashboard_prefs` | `HomeDashboardRepository` | Home dashboard section order and hidden section IDs |

## Cloud Backup & Device Transfer Exclusion

Both `app/src/main/res/xml/backup_rules.xml` and `app/src/main/res/xml/data_extraction_rules.xml` enforce a strict allowlist containing only `shubhodaya_user_prefs.xml`. All four Phase 4C preferences files are therefore **automatically excluded** from Android cloud backup and device-to-device transfer.

## Privacy Guarantees

- **Zero cloud transmission:** Family profiles, personal events, reminder logs, and dashboard preferences are never sent to Supabase, Gemini (`ai-proxy`), or any analytics/advertising SDK.
- **Zero sensitive identifiers or extra permissions:** No Aadhaar numbers, phone numbers, contact list access, or precise GPS location permissions are requested or stored.
- **Optional fields:** Birth date, birth time, birth city, Rasi, and Nakshatra are strictly optional. Manual Rasi and Nakshatra selections are explicitly flagged `isManualRasi = true` / `isManualNakshatra = true`.
- **Widget privacy default:** `showUpcomingEventOnWidget` defaults to `false`. Home-screen widgets hide private personal event titles (`widget_personal_event` has `visibility="gone"`) unless the user explicitly enables the toggle in `More → Reminders`.
- **Full local wipe:** Users can erase all family profiles and personal events at once via **Delete All Local Data** in `More → My Family`.
- **No mandatory login:** All Phase 4C features operate completely offline without authentication.

## Backend Change Summary

No Supabase database or Edge Function changes required for this phase.
