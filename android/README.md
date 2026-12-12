# SOS Alert (offline)

An Android app that texts an SOS with your GPS location to up to 10 emergency contacts.
No internet is used: location comes from the phone's GPS chip and the alert goes out as a normal SMS.

## How it works
- Save up to 10 contacts (type a number or pick one from the phone's contacts).
- Tap the big SOS button. You get 5 seconds to cancel, or press "Send now".
- The app waits up to 20 seconds for a fresh GPS fix, then texts every contact:
  your message, a Google Maps link and the latitude/longitude.
- If GPS can't get a fix in 20 seconds, it sends the last known location straight away,
  keeps looking for up to 3 more minutes, and sends an "SOS UPDATE" with the exact spot when found.
- "Check my GPS location" tests GPS without sending any SMS.

## Build
- Android Studio: open this folder, then Build > Build APK(s).
- Command line on Ubuntu/Debian without Android Studio:
  `sudo apt install openjdk-17-jdk aapt apksigner zipalign dalvik-exchange android-sdk-platform-23`
  then `bash build-apk.sh`. It asks for a keystore password and creates `sos-release.keystore`
  on the first run. Keep that file private and backed up: updates must be signed with the same key.

## Notes
- Sending needs mobile signal and SMS balance; it does not need mobile data or Wi-Fi.
- GPS works best outdoors. Indoors the first fix can take a minute or more.
- Apps that send SMS are hard to publish on Google Play, so this is meant for direct install (sideloading).
