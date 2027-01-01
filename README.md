# FOSDEM 2027 Planner

An independent Android planner by skHosting.eu for the FOSDEM weekend in Brussels. Browse the schedule offline, bookmark talks, compare overlaps and find rooms on the campus map.

## Planning a visit

Use Time to filter by talks in progress or starting within 15 minutes, in Brussels time. My plan shows approximate walking times between buildings for consecutive sessions. Estimates allow one extra minute plus 75 metres per minute on mapped paths and exclude indoor routes.

My plan → Options exports an ICS calendar and offers reminders 5, 10 or 15 minutes before talks. Android may defer reminders without precise alarm access. Optional schedule checks run about twice daily before the conference and every 30 minutes during the weekend, subject to Android scheduling and network availability. The app compares saved talks by UID for changes in times, rooms and cancellations.

## Build

Use OpenJDK 21, Android SDK Platform 36 and the Gradle wrapper. Set `ANDROID_HOME` to your SDK directory.

```sh
./gradlew testDebugUnitTest assembleRelease
```

The default release is unsigned. The Play upload build uses a separate local signing key when `SOLBOSCH_KEY_PASSWORD` is set. No signing key or Belgian Mobility credential is required to build the app.

## Data and assets

- [FOSDEM 2027](https://fosdem.org/2027/schedule/) provides the schedule, speaker names and campus outlines, adapted under CC BY 4.0. The conference name and logo are excluded from that license. The app uses its own icon.
- [Belgian Mobility](https://data.belgianmobility.io/en/data.html?agency=stibmivb) supplies STIB-MIVB open data under CC BY 4.0. The app uses the anonymous WaitingTimes feed for departures. Live vehicles use a [MobilityTwin Brussels](https://mobilitytwin.brussels/auth/login/) token (recommended) or a personal Belgian Mobility VehiclePositions key. Each provider supports a 20, 30 or 60 second interval in the app. Map → Live vehicles → API usage shows local request counts. Credentials are encrypted separately on the device. Each is sent only to its provider. Returning to the map within the refresh interval reuses the most recent response.
- To regenerate the full routes serving the campus and the last scheduled departures, run `python3 tools/vehicle_routes.py path/to/stibmivb-gtfs.zip` from the project root using the static STIB-MIVB GTFS feed. The bundled feed covers 21 December 2026 through 17 January 2027. Last departure times are hidden outside the service calendar. Regenerate with a feed covering the conference before release.
- On the map, tap a vehicle for its estimated route and time to the next stop, or a stop to filter approaching vehicles. The time estimate scales the scheduled segment duration by the distance remaining. Follow keeps the selected vehicle centred. The map briefly animates changes between matched reports and holds the last reported position until the next update. MobilityTwin can provide delays at the previous stop. Tap refresh to load departure times shared with Transit, where you can star a stop and direction. The map discards predictions after two minutes.
- The offline campus map and walking distances are derived from [OpenStreetMap contributors](https://www.openstreetmap.org/copyright) under [ODbL 1.0](https://opendatacommons.org/licenses/odbl/1-0/). To rebuild `campus.js`, `walks.json` and `walking-network.js`, run `python3 tools/campus.py west.osm east.osm` with OSM XML exports covering the bounds listed in the script. The offline layer is bundled and remains available beneath online tiles.
- The [ULB Solbosch map](https://www.ulb.be/fr/solbosch/plan-du-campus) identifies H1 and H2 in its [Portes layer](https://umap.openstreetmap.fr/fr/datalayer/228397/b06ce917-5dbc-47b5-9e15-56ea5affeb00/). Estimates for H use the nearer of the two lower doors on Avenue Paul Héger and the upper entrance facing Janson. [ULB lists the Héger entrance at level 1](https://www.ulb.be/medias/fichier/defibrillateurs-ulb_1696495326643-pdf). Opening during FOSDEM is unconfirmed.
- Map tiles © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). [Leaflet 1.9.4](https://leafletjs.com/) is bundled under the [BSD 2-Clause license](src/main/assets/leaflet-license). Bus and tram symbols are credited in [transport-icons.txt](src/main/assets/transport-icons.txt).

See the [privacy policy](PRIVACY.md) for network requests and local storage.

## License

The app's original source code is licensed under the [Apache License 2.0](LICENSE). Third-party data, artwork and libraries retain the terms described above.
