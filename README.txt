Gulf Watch - US military aircraft (GCC) + world headlines, refreshed hourly. Tablet-friendly.

BUILD THE APK WITH GITHUB (no Android Studio needed)
1. Sign in at github.com (free) and create a new repository (New > give it a name > Create).
2. In the repo choose "uploading an existing file" and drag in everything inside this folder,
   including the hidden .github folder. If .github does not upload, use Add file > Create new file,
   type  .github/workflows/build-apk.yml  as the name and paste in build-apk-workflow.yml.
3. Open the Actions tab > "Build APK". It starts by itself on upload (about 5 minutes).
4. Open the finished run, scroll to Artifacts, download GulfWatch-debug-apk, unzip it.
5. Move app-debug.apk to your tablet and tap it. Allow "install unknown apps" if asked.

Or open this folder in Android Studio and use Build > Build APK(s).

Customise: Feed.kt (aircraft source, GCC box, news feeds) and app/src/main/assets/index.html (the page).
