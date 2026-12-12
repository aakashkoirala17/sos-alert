# Contributing to SOS Alert

Thanks for helping. SOS Alert is a safety app, so changes are kept small, clear and well tested.

## Ways to help
- **Report a bug:** open an [Issue](../../issues/new/choose) and pick "Bug report". Say which version (Android app or web), your phone and Android version, what you did and what happened.
- **Suggest a feature:** open an Issue and pick "Feature request".
- **Fix or add something:** send a pull request (steps below). For bigger changes, open an Issue first so we can agree on the idea.

## Sending a change
1. Fork this repository to your GitHub account.
2. Create a branch for your change: `git checkout -b fix-gps-timeout`.
3. Make the change and test it (see below).
4. Commit with a short message that says what changed and why.
5. Push the branch and open a pull request against `main`. Fill in the template.
6. The maintainer reviews it, may ask for changes, and merges it or closes it.

## Project layout
- `index.html`, `sw.js`, `manifest.webmanifest`, `icon-*.png`: the web version (served by GitHub Pages from the repository root).
- `android/`: the Android app (Java, no libraries, minSdk 21, targetSdk 34).

## Building and testing

### Android app
- Android Studio: open the `android/` folder, then Build > Build APK(s).
- Command line on Ubuntu/Debian: see `android/README.md`.
- Test on a real phone with **your own number** as the only contact. Check:
  - the 5-second countdown and Cancel work;
  - the SOS text arrives with a working Google Maps link;
  - with Location off, the SOS still goes out without a location;
  - indoors, the last known location is sent and an update follows outdoors.

### Web version
- Serve the repository root over http on your computer, for example `python3 -m http.server 8000`, and open `http://localhost:8000` (localhost counts as secure, so GPS works).
- On a phone, test on your fork's GitHub Pages address (https is needed for GPS and offline use).
- Check that the messages app opens with the text and numbers filled in, and that the page reopens with no internet after the first visit.
- If you change any file the page loads, bump `CACHE` in `sw.js` (for example `sos-alert-v2`) so phones pick up the new version.

## Rules
- **Never commit signing keys** (`*.keystore`, `*.jks`), passwords, or real phone numbers. `.gitignore` blocks key files; don't force-add them.
- Keep the app working fully offline: no internet calls, trackers, analytics or ads.
- Keep the SOS text in plain characters so it fits in as few SMS as possible.
- Don't add libraries unless there is a strong reason.
- Never send real SOS messages to other people while testing.

## License
By contributing, you agree that your contributions are licensed under the [MIT License](LICENSE).
