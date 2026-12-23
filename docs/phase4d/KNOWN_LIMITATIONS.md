# Shubhodayam — Phase 4D Known Limitations

1. **Straight-Line Distances Only:** Haversine great-circle calculations measure straight-line distance from the selected reference city, not driving road distance or live travel time. External Maps apps provide turn-by-turn road navigation.
2. **No Device GPS Integration (By Design):** To minimize Android permissions and protect privacy, Phase 4D uses the user's chosen city coordinates rather than requesting `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION`.
3. **Offline Curated Scope:** Phase 4D ships 24 major Andhra Pradesh (12) and Telangana (12) temples offline. Smaller local/district shrines can be expanded in future phases.
4. **No Live Darshan Timings / Queue API:** Darshan hours, ticket quotas, and seva prices are not fetched live; official portal links are provided instead.
5. **Local-Only Persistence:** Temple favorites, visited dates, personal notes, and pilgrimage itineraries are stored locally and excluded from Android cloud backup (`backup_rules.xml`).
6. **External Portal Reachability:** Official URLs were catalog-checked for `https://` scheme formatting, not live HTTP probed from the offline build container.
7. **No Physical Device / Emulator QA & No Git Remote:** Interactive UI/map-intent testing on physical hardware and remote GitHub commit/push/CI status verification were not executed inside this container.
