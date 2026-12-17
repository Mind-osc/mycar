myCar 0.8.2-alpha: Spotify's sign-in on the phone goes past the email address again.

## Spotify
- Signing in to Spotify on the phone (Settings > Music > "Sign in on the phone") stopped at "Oops! Something went wrong" right after the email address, where the phone's own browser went on (issue #47).
- The reason: the sign-in page introduced itself as a computer (the identity the car's Spotify player uses), and Spotify's sign-in check turns that away on a phone, even with every detail agreeing. It turns away the plain Android WebView too.
- Now Spotify's sign-in page introduces itself as the phone's own browser: Chrome's user agent on Android, without WebView's marks, and client hints to match. The car's Spotify player stays as it was, and the sign-in still lands in the same place, so after it the car's player is signed in.
- Already signed in? Nothing changes. The other services' sign-ins are as they were.

## Checked
- Built and unit-tested in CI (the phone browser's user agent and brands made from the web engine's own).
- In CI, on Android 17, a made-up address typed into Spotify's sign-in inside myCar, Continue pressed: before, "Oops! Something went wrong" (also with a computer identity whose details all agreed, and with WebView's own); now "Email isn't linked to a Spotify account", as in a phone's Chrome.
- Not tried with a real Spotify account (signing in all the way, then the player in the car).
