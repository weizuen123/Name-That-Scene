# Name That Scene

A movie quiz for Android. You see a still from a film and guess which movie it is.

<p>
  <img src="docs/screenshots/home.png" width="200" alt="Home screen">
  <img src="docs/screenshots/classic.png" width="200" alt="Classic mode">
  <img src="docs/screenshots/flash.png" width="200" alt="Flash mode">
  <img src="docs/screenshots/answer.png" width="200" alt="Answer revealed">
</p>

## Game modes

| Mode | How it works |
|---|---|
| **Classic** | 10 scenes, 3 tries each. A right answer scores 300, 200 or 100 points. |
| **Flash** | The scene shows for one second. 5 tries, worth 500 down to 100. Seeing it again costs 100. |
| **Daily** | The same 10 scenes for everyone, one go a day, with a leaderboard. |
| **Duel** | Challenge a friend to the same 10 scenes. Each of you plays in your own time. |
| **Live** | Share a code and race a friend on the same scene. The first right answer takes the round. |

Signed-in players also get a weekly leaderboard for Classic and Flash, with a Friends and an Everyone tab.

## Built with

- Kotlin, Jetpack Compose, Material 3, Navigation 3
- [TMDB API](https://www.themoviedb.org/documentation/api) for movies and scene images
- Firebase Authentication (Google sign-in through Credential Manager)
- Cloud Firestore for profiles, friends, scores, duels and live matches

## Setup

1. Clone the repo and open it in Android Studio.
2. Get a free API key from [TMDB](https://www.themoviedb.org/settings/api) and add it to `local.properties`:
   ```properties
   tmdb.api.key=YOUR_TMDB_KEY
   ```
3. Create a Firebase project and add an Android app with the package name `com.weizuen123.namethatscene`:
   - Turn on **Authentication → Google**.
   - Create a **Firestore** database and publish the rules from [`firestore.rules`](firestore.rules).
   - Add your debug SHA-1 (Gradle → `signingReport`) to the app's fingerprints.
   - Download `google-services.json` into the `app/` folder.
4. Run the app.

`local.properties`, `google-services.json` and keystores are git-ignored. Never commit them.

## Releases

Pushing a tag such as `v1.1` builds a signed AAB and APK on GitHub Actions and attaches them to a GitHub Release ([workflow](.github/workflows/build_on_tag.yml)). The tag must match `versionName` in `app/build.gradle.kts`, and `versionCode` must go up for every Play upload.

The workflow needs these repository secrets:

| Secret | Value |
|---|---|
| `TMDB_API_KEY` | TMDB API key |
| `GOOGLE_SERVICES_JSON_BASE64` | `app/google-services.json`, base64-encoded |
| `RELEASE_KEYSTORE_BASE64` | Upload keystore, base64-encoded |
| `RELEASE_STORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Key alias |
| `RELEASE_KEY_PASSWORD` | Key password |

## Credits

This product uses the TMDB API but is not endorsed or certified by TMDB. Movie data and images come from [The Movie Database](https://www.themoviedb.org/).
