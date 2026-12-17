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

Classic and Flash work without an account. Daily, Duel and Live need you to sign in.

## Accounts and friends

- **Google sign-in.** One tap, no password to make.
- **Friend code.** Every player gets a 6-character code to share with friends.
- **Friends list.** Add a friend by their code, and remove them any time.
- **Weekly leaderboard.** Your best Classic and Flash scores for the week, ranked among your friends or everyone.
- **Delete account.** Removes your profile, friends, scores, duels and matches.

## Built with

- Kotlin, Jetpack Compose, Material 3, Navigation 3
- [TMDB API](https://www.themoviedb.org/documentation/api) for movies and scene images
- Firebase Authentication (Google sign-in through Credential Manager)
- Cloud Firestore for profiles, friends, scores, duels and live matches

## Credits

This product uses the TMDB API but is not endorsed or certified by TMDB. Movie data and images come from [The Movie Database](https://www.themoviedb.org/).
