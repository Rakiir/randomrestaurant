# randomrestaurant  
An app to solve the "I don't know, where do you want to eat" issue my girlfriend and I have.  

It comes in two versions:

+ **Android app** (in _/android_), a native Kotlin + Jetpack Compose app.
+ **Angular web app** (in _/src_), the original version, hosted on Stackblitz.com.

## Android app

Pick a location and the app suggests a random restaurant there. It never suggests the same place twice in a row.

### Get the APK
Every push that touches _/android_ runs the **Android build** GitHub Action. Open the run under the repository's **Actions** tab and download the `random-restaurant-debug-apk` artifact, then install `app-debug.apk` on your phone (you may need to allow installs from unknown sources).

### Build it yourself
Open the _/android_ folder in Android Studio and press Run, or from the command line:

```
cd android
./gradlew assembleDebug
```

The APK is written to _android/app/build/outputs/apk/debug/app-debug.apk_.

### Customize it
Edit _android/app/src/main/java/com/randomrestaurant/app/Restaurants.kt_. Each `Location` has a name, an icon and its list of restaurants. Change the names and lists, or add and remove whole locations; each location gets its own button.

## Angular web app

To modify the web app for your own uses:  
+ Go to _/src/app/restaurants.ts_ and edit the lists of restaurants with your desired restaurants.  
+ Go to _/src/app/top-bar/top-bar.component.ts_ and change the name of the _locName1_ and _locName2_ variables to the names of your desired cities/locations you'd like to use.  
