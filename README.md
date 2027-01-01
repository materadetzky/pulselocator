# Pulse Locator v3 (Real OpenStreetMap + Verified Friends + Notifications)

Upgraded to a real working app:
- **Real OpenStreetMap (`osmdroid`)** centered on your actual GPS coordinates (`lastLat`, `lastLng`).
- **Friends-only visibility**: The map only draws pins for usernames you have actually added as friends.
- **Verified Add Friend**: Checks Supabase `profiles` before adding—if the username does not exist, it shows an error and refuses to add it.
- **Background Notifications & Walkie-Talkie**: `LocationForegroundService` polls for new chat messages and incoming walkie-talkie clips in the background, triggers real Android notifications on a high-priority channel, and plays incoming audio even when the app is closed.
