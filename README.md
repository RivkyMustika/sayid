# Sayid

Sayid is an Android prayer reminder app built in memory of a father who always called when it was time to pray.

## Features

- **Jadwal page**: requests GPS permission, reverse-geocodes the current area, fetches today's Indonesian prayer schedule from Kementerian Agama RI data via the MyQuran API, and can schedule same-day prayer alarms.
- **Kiblat page**: uses the phone sensors and GPS location to draw a compass needle toward the Kaaba.
- **Setting page**: toggles adzan notifications and vibration, supports a user-selected MP3 adzan file, and falls back to the device notification sound when no MP3 is selected.
- **About page**: shares the memorial message and reserves a donation box area for the masjid donation account number.

## Build

This repository is a plain Android Java project. In an environment with the Android Gradle Plugin and Android SDK available, run:

```bash
gradle :app:assembleDebug
```

The current app does not bundle adzan audio, so only user-provided or device sounds are used until a clearly licensed free adzan recording is added.
