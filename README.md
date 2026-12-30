# FOSDEM 2027 Planner

An independent Android planner by skHosting.eu for the FOSDEM weekend in Brussels. Browse the schedule offline, bookmark talks, compare overlaps and find rooms on the campus map.

## Build

Use OpenJDK 21, Android SDK Platform 36 and the Gradle wrapper. Set `ANDROID_HOME` to your SDK directory.

```sh
./gradlew testDebugUnitTest assembleRelease
```

The default release is unsigned. The Play upload build uses a separate local signing key when `SOLBOSCH_KEY_PASSWORD` is set. No signing key or Belgian Mobility credential is required to build the app.

## Data and assets

- [FOSDEM 2027](https://fosdem.org/2027/schedule/) provides the schedule, speaker names and campus outlines, adapted under CC BY 4.0. The conference name and logo are excluded from that license. The app uses its own icon.
- [Belgian Mobility](https://data.belgianmobility.io/en/data.html?agency=stibmivb) supplies STIB-MIVB open data under CC BY 4.0. The app uses the anonymous WaitingTimes feed for departures. Live vehicle estimates require a personal VehiclePositions key. The key stays encrypted on the device and is sent only to Belgian Mobility.
- To regenerate the full routes serving the campus and the last scheduled departures, run `python3 tools/vehicle_routes.py path/to/stibmivb-gtfs.zip` from the project root using the static STIB-MIVB GTFS feed. The bundled feed covers 21 December 2026 through 17 January 2027. Last departure times are hidden outside the service calendar. Regenerate with a feed covering the conference before release.
- On the map, tap a vehicle for its estimated route and time to the next stop, or a stop to filter approaching vehicles. The time estimate scales the scheduled segment duration by the distance remaining. Tap refresh to load departure times shared with Transit. The map discards predictions after two minutes.
- Map tiles © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). [Leaflet 1.9.4](https://leafletjs.com/) is bundled under the [BSD 2-Clause license](src/main/assets/leaflet-license). Bus and tram symbols are credited in [transport-icons.txt](src/main/assets/transport-icons.txt).

See the [privacy policy](PRIVACY.md) for network requests and local storage.

## License

The app's original source code is licensed under the [Apache License 2.0](LICENSE). Third-party data, artwork and libraries retain the terms described above.
