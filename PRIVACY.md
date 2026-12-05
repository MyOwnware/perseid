# Privacy

**In short:** Perseid has no account, no ads, no analytics, no tracking and no server of its own. What you download and how you use the app stays on your phone. Perseid goes online only for the things listed below.

## When Perseid goes online

| What you do | Who Perseid contacts | What they can see |
| --- | --- | --- |
| Paste, share or enter a link and ask for a preview | The site the link points to, and the services that supply its title and thumbnail | Your IP address and that link |
| Tap **Download** | The same site, to get the file. A download can retry on its own after a lost connection. | Your IP address and that link |
| Tap **Update download engine** | GitHub, to find and fetch a newer yt-dlp engine. The update installs only after you confirm, and its signature is checked. | Your IP address |
| Tap **App updates**, or turn on **Check automatically** (off by default) | GitHub, to read the latest Perseid version. When turned on, at most once a day, when you open the app. | Your IP address |
| Tap **Download** or **What's new** on an update | Your browser opens the Perseid release on GitHub | Your IP address |

Perseid never sends your links, history or files to GitHub. Playing saved files needs no network.

## What stays on your phone

- **Your library:** finished files in `Download/Perseid/`. Android may keep them after you uninstall Perseid. **Settings → Storage → Clear** deletes them all.
- **App data:** settings, download links, titles, thumbnails, progress, folders, playback positions and unfinished downloads, in private app storage.
- **No backups:** private app data is excluded from Android backup and device transfer.
- **No logging:** release builds do not log links, titles or file names.

## Permissions

| Permission | Why |
| --- | --- |
| Internet | Previews, downloads and the updates you ask for |
| Notifications (Android 13+) | Show download progress and finished files. Perseid asks once, the first time you open it. If you decline, progress still shows in the app. |
| Foreground service, data sync, user-initiated jobs | Keep a download running when you leave the app, and after a lost connection |
| Network state, wake lock, run at startup | Wait for a connection, keep the phone awake during a transfer, and continue queued downloads after a restart |
| Media playback service | Keep audio playing in the background, with controls in the notification and on the lock screen |

Perseid needs no storage permission. Like any media player, its playback controls show the title, author and thumbnail of what is playing to Android, Bluetooth devices and apps you gave notification access.
