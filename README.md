# SOS Alert

Free, open-source SOS app. Save up to 10 emergency contacts, press SOS, and they get a text with your GPS location (a Google Maps link plus latitude and longitude). No internet needed: location comes from the phone's GPS and the alert goes out as SMS over mobile signal.

## Download
- **Android:** [SOS-Alert.apk](https://github.com/aakashkoirala17/sos-alert/raw/main/download/SOS-Alert.apk) (version 1.1, Android 5+). Open it on your phone and allow installing from unknown sources.
- **Web:** https://aakashkoirala17.github.io/sos-alert/

## Two versions

| | Android app (`android/`) | Web app (this folder) |
|---|---|---|
| Sends the SMS | By itself, to all contacts | Opens your messages app with the text and numbers filled in; you press Send |
| Works offline | Yes | Yes, after the first visit (add it to your home screen) |
| Install | Sideload the APK | Open the web page |

## Android app
- 5-second countdown with Cancel, then texts every saved contact.
- Waits up to 20 seconds for a fresh GPS fix; otherwise sends the last known location, keeps looking for 3 more minutes and sends an "SOS UPDATE" with the exact spot.
- "Check my GPS location" tests GPS without sending anything.
- Plain Android (Java, no libraries), minSdk 21, targetSdk 34.
- Build: open `android/` in Android Studio and choose Build > Build APK(s), or see `android/README.md` for a command-line build.

Apps that send SMS are hard to publish on Google Play, so the APK is meant for direct install.

## Web app
`index.html`, `sw.js` (offline cache) and `manifest.webmanifest`. Host the folder on any https site (GitHub Pages works). GPS and offline use need https.

## Notes
- Sending needs mobile signal and SMS balance, not mobile data.
- GPS works best under open sky; the first fix indoors can take a minute or more.
- Test with your own number before relying on it.

## Contributing
Bug reports, ideas and pull requests are welcome. See [CONTRIBUTING.md](CONTRIBUTING.md).

## License
MIT, see [LICENSE](LICENSE).
