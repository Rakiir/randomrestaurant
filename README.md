# Random Restaurant
An Android app to solve the "I don't know, where do you want to eat" issue my wife and I sonetimes have.

The app starts empty: open settings (bottom right) to add your categories and restaurants.

The main screen has two tabs. **Location** has a button for each category (like a part of town). **Cuisine** has a button for each cuisine among your visible restaurants, gathered from all categories. Both tabs have an **I'm Feeling Lucky** button that picks from every category that isn't hidden. Tap a button and the app suggests a random restaurant there. It never suggests the same place twice in a row. For the picked restaurant you get:

+ **Directions**, which opens Google Maps with directions to it.
+ **Menu**, which opens a Google search for its menu.
+ **Hours** for every day of the week, from Google (needs a Places API key, see below).

With a Google Places API key, the app only picks restaurants that are open now or open within 30 minutes. You can change the minutes, or turn this off, in settings.

Tap the settings button in the bottom right to:

+ Add new categories, and rename or delete them. Each category has an area (like "Columbus, OH") that's added to Google searches so the nearby restaurant is found.
+ Pick the color of each category's button and its text (tap the pencil next to the category), and of the I'm Feeling Lucky button.
+ Hide a category so its button doesn't show on the main screen, without losing its restaurants.
+ Reorder the category buttons with the up and down arrows.
+ Add or remove restaurants in each category, each with an optional cuisine. Tap a restaurant to rename it or change its cuisine. With a Places API key, adding a restaurant shows Google's matches near the category's area with their addresses, so you can tap the right one (for example, which McDonald's). Its cuisine is filled in from Google if you didn't type one. The pin next to an older restaurant confirms its address the same way.

### Keeping your data
Your changes are saved on the phone, and app updates never remove them. Android deletes an app's data when it's uninstalled, so to keep everything through a reinstall, go to **Settings > Backup file > Save to a file** and pick a spot like Documents or Google Drive. Every change is then also written to that file. After reinstalling, the app offers to restore from it (or use **Restore** in settings). If your phone's Google backup is on, Android may also restore the data on its own.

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
