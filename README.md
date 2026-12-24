# Mass Delete

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="App icon" width="96">

Clean up the photos and videos on an Android device. Go through them one by one, tick the ones you don't need, and delete all the ticked files whenever you want. The app then continues from where you were.

## Features

- View the entire storage or one folder
- Choose the order: newest, oldest, largest or smallest first, or by name (A to Z or Z to A)
- Tick a file to mark it for deletion and move on to the next one
- Delete the ticked files at any moment, without losing your place
- Review the ticked files as tiles before deleting, and untick the ones you ticked by mistake
- Move files to the trash or delete them permanently (Android 11+)
- Pinch or double-tap to zoom into photos
- Videos play automatically, muted until you unmute them
- Asks before exiting if there are ticked files you didn't delete
- Works with access to all files, or only to the ones you select (Android 14+)
- Private: no ads, no tracking and no internet permission, so your files never leave the device

## Requirements

Android 5.0 (API 21) or newer, up to Android 17 (API 37).

## Usage

1. Open the app and allow access to your photos and videos.
2. Choose the order and what to view, and press **Start**. Subfolders are listed separately.
3. Swipe or use **Previous** and **Next** to move between files. Use **Tick to delete** to tick or untick a file.
4. Press **Delete** at the top to review the ticked files. Tap a file to untick it, or to tick it again.
5. Press **Delete** at the bottom and confirm. Only the files that are still ticked are deleted.

On Android 11 and newer, keep **Move to trash** ticked to be able to recover the files for about 30 days. The confirmation there comes from Android itself. On older versions, files are always deleted permanently.

Press Back to return to the previous screen. Ticks are lost when you exit to the first screen, but no files are deleted.

### Known limitation

On Android 10 and older, files on an SD card may not be deletable, because Android doesn't let apps change them directly. The app tells you when a file couldn't be deleted.

## Build and install

You need JDK 17 or newer and the Android SDK (API 37). The easiest way is to open the project in [Android Studio](https://developer.android.com/studio) (Rabbit 2, 2026.2.2, or newer) and press **Run**.

From the command line, set `ANDROID_HOME` to your Android SDK folder, connect a device with USB debugging enabled, and run:

```bash
git clone https://github.com/shja88/MassDelete.git
cd MassDelete
sh ./gradlew installDebug
```

On Windows, use `gradlew.bat installDebug` for the last step.

To only build the APK, run `assembleDebug` instead. The result is in `app/build/outputs/apk/debug/`.

## Tests

Unit tests, no device needed:

```bash
sh ./gradlew testDebugUnitTest
```

On-device tests, with an emulator or a device connected:

```bash
sh ./gradlew connectedDebugAndroidTest
```

The on-device tests run on every connected device and uninstall the app when they finish, so use an emulator. They add their own files in `Pictures/MassDeleteTest` and delete them afterwards. They expect the device to be in English.

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

## Built with

Kotlin, AndroidX (including Media3) and [Glide](https://github.com/bumptech/glide).

## License

Copyright (C) 2026 Shalom Jamil

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.

This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the [LICENSE](LICENSE) file for details.

SPDX-License-Identifier: GPL-3.0-or-later
