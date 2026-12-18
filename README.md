# randomrestaurant
An Android app to solve the "I don't know, where do you want to eat" issue my girlfriend and I have.

Pick a location and the app suggests a random restaurant there. It never suggests the same place twice in a row. For the picked restaurant you get:

+ **Directions**, which opens Google Maps with directions to it.
+ **Menu**, which opens a Google search for its menu.
+ **Hours** for every day of the week, from Google (needs a Places API key, see below).

Tap the settings button in the bottom right to add or remove restaurants for each location. Your changes are saved on the phone, and **Reset to defaults** brings back the original list.

## Get the APK
Every push runs the **Android build** GitHub Action. Open the run under the repository's **Actions** tab, download the `random-restaurant-debug-apk` artifact, and install `app-debug.apk` on your phone (you may need to allow installs from unknown sources).

## Opening hours (Google Places API key)
Hours come from the Google Places API, which needs an API key:

1. In the [Google Cloud console](https://console.cloud.google.com/), create a project, turn on billing, and enable **Places API (New)**.
2. Create an API key. Restrict it to **Places API (New)**, and preferably to Android apps with package `com.randomrestaurant.app`.
3. Give the key to the build:
   + For the GitHub build, add it as a repository secret named `PLACES_API_KEY` (Settings > Secrets and variables > Actions).
   + For a local build, add `PLACES_API_KEY=your-key` to `local.properties`.

Without a key the app works as before and shows a note where the hours would be.

## Build it yourself
Open the project in Android Studio and press Run, or from the command line:

```
./gradlew assembleDebug
```

The APK is written to _app/build/outputs/apk/debug/app-debug.apk_.

## Customize the starting lists
Edit _app/src/main/java/com/randomrestaurant/app/Restaurants.kt_. Each `Location` has a name, an icon, a search area (added to Google searches so the nearby restaurant is found) and its starting list of restaurants. You can add or remove whole locations there; each location gets its own button.
