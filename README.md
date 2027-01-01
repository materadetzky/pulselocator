# Pulse Locator (Android)

Ready-to-build Android project with a GitHub Actions workflow that compiles the debug APK in the cloud.

## How to build your APK
1. Create a new GitHub repository and upload **all files** from this ZIP (keeping the `.github/workflows/build-apk.yml` folder intact).
2. *(Optional)* Go to **Settings → Secrets and variables → Actions** and add:
   - `SUPABASE_URL`: your Supabase Project URL
   - `SUPABASE_KEY`: your Supabase Publishable Key (`sb_publishable_...`)
3. Open the **Actions** tab → **Build Pulse APK** → **Run workflow**.
4. When it finishes (about 2–3 minutes), download **`Pulse-Locator-APK`** from the **Artifacts** section and install `app-debug.apk` on your Android phone.
