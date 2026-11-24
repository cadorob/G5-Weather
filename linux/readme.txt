G5-WEATHER - LINUX LOCATION
===========================

G5-Weather tries the Linux GeoClue location service through D-Bus if it is already available.

If the system offers a location permission prompt, choose Allow or Deny, as you prefer.
If GeoClue is missing, disabled, denied, or cannot find a location, G5-Weather automatically tries IP geolocation instead.

You do not need to install GeoClue, edit Linux settings, or configure D-Bus to use the app.

TEST
----
1. Open G5-Weather normally
2. Open Choose Location and click "Use my current location"
3. Check the status and suggested location(s)

"Linux location found" means native detection worked.
"IP fallback" means the app used its online IP providers instead.

The repository includes linux/g5-weather.desktop for future packaging, but its presence in the project folder does not register it with your desktop. Some Linux systems may therefore deny GeoClue access and use the IP fallback.
