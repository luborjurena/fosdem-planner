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
- The [ULB Solbosch map](https://www.ulb.be/fr/solbosch/plan-du-campus) supplies [entrance names and approach points](https://umap.openstreetmap.fr/fr/datalayer/228397/b06ce917-5dbc-47b5-9e15-56ea5affeb00/). See [Campus entrances](#campus-entrances) for the door locations and their limitations.
- Map tiles © [OpenStreetMap contributors](https://www.openstreetmap.org/copyright). [Leaflet 1.9.4](https://leafletjs.com/) is bundled under the [BSD 2-Clause license](src/main/assets/leaflet-license). Bus and tram symbols are credited in [transport-icons.txt](src/main/assets/transport-icons.txt).

See the [privacy policy](PRIVACY.md) for network requests and local storage.

## Campus entrances

Checked on 1 January 2027 against ULB, OpenStreetMap and the [FOSDEM building H plan, page 14](https://archive.fosdem.org/2023/assets/booklet/booklet_2023-9c6039f1cdbcccb3cf6157da8dec2f99a3f54f7d4b0eaf6fbbfcbed55e0af05d.pdf#page=14). The [2027 room list](https://fosdem.org/2027/schedule/building/h/) confirms the rooms. Door availability during the conference is unconfirmed. Walks end at the nearest mapped entrance and exclude indoor travel.

| Entrance | Position on the map | How to recognise it |
| --- | --- | --- |
| H1 | ULB point 50.812592, 4.379865 | Under the [mural on Avenue Paul Héger](https://panoramax.openstreetmap.fr/images/79/70/32/61/8c54-47fe-b9b0-5b4cd9dbf964.jpg), level 1 for H.13xx |
| H2 | Approximate door 50.812904, 4.380771 | Towards F, [up the steps](https://panoramax.openstreetmap.fr/images/68/4e/b6/0c/941a-4ffc-8202-9b7142d3221d.jpg) to level 2 for H.2215. The ULB point 50.812850, 4.380804 marks the street approach. |
| H · J | [OSM node 4664238004](https://www.openstreetmap.org/node/4664238004) | [Across the path from Janson](https://panoramax.openstreetmap.fr/images/60/2f/42/ec/be23-41ff-a754-fc10d50208aa.jpg), on the H.13xx corridor in the [navigation plan](https://github.com/FOSDEM/maps/blob/533c7a4/doors/h1-janson.json) |

To estimate the H2 setback, align the [historical FOSDEM outline](https://github.com/FOSDEM/maps/blob/533c7a4/buildings/h.json) to [OSM building H](https://www.openstreetmap.org/way/203933711) in Belgian Lambert 72. The control corners (295.91, 38.72), (295.86, 146.22) and (262.88, 38.72) correspond to nodes 242935267, 242935266 and 242935264. The [H2 door centre](https://github.com/FOSDEM/maps/blob/533c7a4/doors/5479e0a3efd36.json) falls about 6.5 m from the ULB point. The same alignment places [H1](https://github.com/FOSDEM/maps/blob/533c7a4/doors/5465053a6e692.json) within 0.3 m of its ULB point and the Janson-side entrance about 1 m from its OSM node. These are differences between plans. The positions have not been surveyed on site.

ULB also marks an [F1 entrance](https://panoramax.openstreetmap.fr/images/fa/f8/cb/7a/0967-498f-ad97-177e13114556.jpg) within 0.6 m of the end of [footway 96852559](https://www.openstreetmap.org/way/96852559). The app uses that endpoint. The seven U entrance labels follow ULB's wing references. Linked panoramas by tykayn, Panoramax, 29 December 2023, [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/).

## License

The app's original source code is licensed under the [Apache License 2.0](LICENSE). Third-party data, artwork and libraries retain the terms described above.
