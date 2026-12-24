# Contributing

Thanks for helping improve Mass Delete!

For anything bigger than a small fix, please open an issue first, so we can agree on the idea before you spend time on it.

## Before you submit a pull request

1. **Fork the repository** and create a branch from `main`. Changes to `main` are made through pull requests.

2. **Set up the project** as described in the [README](README.md#build-and-install).

3. **Make your change.** Keep the pull request to one topic, and follow the style of the surrounding code. Please keep these in mind:
   - The app supports Android 5.0 (API 21) and newer. Check that new APIs and library versions do too.
   - The app is private by design: no ads, no tracking and no internet permission.
   - The app deletes people's files. Never delete anything the user didn't tick and confirm.

4. **Add or update tests** for the behavior you changed. A bug fix should include a test that fails without the fix.

5. **Run all the tests (mandatory).** Pull requests with failing tests won't be merged. GitHub also runs them on every pull request, but running them yourself first saves time.

   Unit tests and lint, no device needed:

   ```bash
   sh ./gradlew testDebugUnitTest lintDebug
   ```

   On-device tests, with an emulator running:

   ```bash
   sh ./gradlew connectedDebugAndroidTest
   ```

   On Windows, use `gradlew.bat` instead of `sh ./gradlew`.

   > **Warning:** the on-device tests run on every connected device, add and delete test files, and uninstall the app when they finish. Use an emulator and disconnect your own devices.

6. **Try the change in the app**, and update the README if you changed how the app is used or built.

7. **Open the pull request** against `main`. Describe what you changed and why, and list the Android versions you ran the tests on. For visible changes, add a screenshot that doesn't show private photos or videos.

## Reporting a bug

Open an issue with the steps to reproduce it, what you expected, what happened instead, and your device and Android version.

## License

By contributing, you agree that your contribution is licensed under [GPL-3.0-or-later](LICENSE), like the rest of the project. Only submit work, including images and icons, that you have the right to share under that license.
