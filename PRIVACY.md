# FOSDEM 2027 Planner privacy policy

Published by skHosting.eu. Contact support@skhosting.eu for privacy questions.

Your saved talks and downloaded schedule stay on your device. The app stores your selections until you remove them, clear app storage or uninstall the app. It replaces the cached program when it receives an updated schedule. No account is required. The app has no advertising, analytics or tracking software.

Reminder preferences, saved talk times, schedule change notices, a favorite stop and direction, and local API request counts stay on your device. If you enable schedule change notifications, Android periodically downloads the public FOSDEM calendar in the background. The app compares changes locally. Reminders use Android alarms. If you export a calendar, Android saves the selected talks to the location you choose, which may be a cloud storage provider.

The app connects directly to fosdem.org over HTTPS to download the schedule and speaker list. When you open the map it requests map tiles from tile.openstreetmap.org. The app also includes an offline campus map and calculates walking estimates locally. Opening or refreshing Transit or tapping refresh on the map retrieves the citywide STIB-MIVB waiting times from the Belgian Mobility open data portal (api-management-discovery-production.azure-api.net). The selected stop is saved on the device and filtered locally. These requests expose your IP address and standard network headers to the respective service. Tile requests identify the area shown on the map. The app does not send your personal schedule to these services.

Location is off by default. If you enable it, the app requests Android location permission to display your position and estimate walking times while the campus map is open. It processes your coordinates on the device and discards them when you leave the map or turn location off in Settings & info. Centering the online map on your position can reveal the surrounding area through tile requests.

If you enable Live vehicles, the app encrypts your selected provider’s credential on your device using Android Keystore. While the map is open, it fetches vehicle positions over HTTPS using your Belgian Mobility key at api.belgianmobility.io or your MobilityTwin token at api.mobilitytwin.brussels. Each credential is stored separately and sent only to its provider. The app estimates positions near campus locally. You can pause updates or delete the key in Map → Live vehicles.

The providers operate their own services and control their server logs and retention. See the [FOSDEM privacy policy](https://fosdem.org/2027/privacy/), [OpenStreetMap Foundation privacy policy](https://osmfoundation.org/wiki/Privacy_Policy) and [Belgian Mobility data terms](https://data.belgianmobility.io/en/terms.html). Links to event pages and other websites open in your browser.

skHosting.eu receives no app usage logs or personal schedules. If you email support, we use your address and message to answer you and keep the correspondence only as long as needed for support. You can request deletion by emailing support@skhosting.eu.
