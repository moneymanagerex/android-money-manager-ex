# MoneyManagerEx for Android

See our homepage at [android.moneymanagerex.org](http://android.moneymanagerex.org/) for more user-oriented information.

New [User Manual](https://android.moneymanagerex.org/usermanual/) is there.

## Badges
[![GitHub License](https://img.shields.io/github/license/moneymanagerex/android-money-manager-ex)](https://github.com/wolfsolver/android-money-manager-ex/tree/master?tab=License-1-ov-file)
[![GitHub Release](https://img.shields.io/github/v/release/moneymanagerex/android-money-manager-ex?include_prereleases&label=github%20release)](https://github.com/moneymanagerex/android-money-manager-ex/releases/latest)
[![F-Droid Version](https://img.shields.io/f-droid/v/com.money.manager.ex?include_prereleases&label=f-droid%20release)](https://f-droid.org/it/packages/com.money.manager.ex/)
[![GPlay Version](https://img.shields.io/endpoint?color=green&logo=google-play&logoColor=green&url=https%3A%2F%2Fplay.cuzi.workers.dev%2Fplay%3Fi%3Dcom.money.manager.ex.android%26gl%3DUS%26hl%3Den%26l%3DAndroid%26m%3D%24version)](https://play.google.com/store/apps/details?id=com.money.manager.ex.android)<img alt="GitHub Downloads (all assets, latest release)" src="https://img.shields.io/github/downloads-pre/moneymanagerex/android-money-manager-ex/latest/total">

[![Build status](https://ci.appveyor.com/api/projects/status/bn231orqqh7bi6um?svg=true)](https://ci.appveyor.com/project/moneymanagerex/android-money-manager-ex)
[![GitHub Issues or Pull Requests](https://img.shields.io/github/issues/moneymanagerex/android-money-manager-ex)](https://github.com/moneymanagerex/android-money-manager-ex/issues)
[![GitHub Issues or Pull Requests](https://img.shields.io/github/issues-pr/moneymanagerex/android-money-manager-ex)](https://github.com/moneymanagerex/android-money-manager-ex/pulls)
[![Crowdin](https://badges.crowdin.net/android-money-manager-ex/localized.svg)](https://crowdin.com/project/android-money-manager-ex)


#### Basic information

Money Manager Ex for Android is a mobile companion to PC/desktop personal finance applications currently available for Windows, Mac OSX and LINUX. It can be used with the same database used by MoneyManagerEx Desktop, or as an addition to GnuCash or other applications that import transactions via .qif files.

#### Download
[<img alt="Get it on F-Droid" src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" width="240">](https://f-droid.org/packages/com.money.manager.ex)
[<img alt="Get it on GitHub" src="https://raw.githubusercontent.com/Kunzisoft/Github-badge/main/get-it-on-github.png" width="240">](https://github.com/moneymanagerex/android-money-manager-ex/releases/latest)
[<img alt="Get it on Google Play" src="http://steverichey.github.io/google-play-badge-svg/img/en_get.svg" width="240">](https://play.google.com/store/apps/details?id=com.money.manager.ex.android)


#### Build Variants & Releases

We provide several build variants depending on the distribution platform and desired features:

* **`*-foss.apk`**: The standard application version, which is also available on F-Droid.
* **`*-restrict.aab`**: The version optimized for the Google Play Store, compiled without the SMS receiver.

**Note on Releases:** New releases are generated automatically via Pull Requests that target branches following the `release/V*` naming convention.

#### Cloud Sync (PocketBase)
Starting from recent versions, the Cloud Sync feature based on PocketBase is fully integrated into all build variants. For technical details on the sync mechanism and to set up your own server, see the [mmex-sync repository](https://github.com/moneymanagerex/mmex-sync).


#### Documentation
- [User Manual](https://android.moneymanagerex.org/usermanual/)

##### Discord Channel (unofficial)
thanks to [snaggletoothlover](https://github.com/snaggletoothlover) unofficial Discord channel for support: [https://discord.gg/XJJP4BQ7FE](https://discord.gg/XJJP4BQ7FE)

#### Contributing

There are several ways you can contribute to the project:

- code
- translation via [MMEX4Android on Crowdin](https://crowdin.net/project/android-money-manager-ex)
- beta testing via [Google Play Open Testing](https://play.google.com/apps/testing/com.money.manager.ex.android)
- donations

#### Translate

If you want to join our translation team: [MMEX4Android on Crowdin](https://crowdin.net/project/android-money-manager-ex)

# Build

To build the project, the following settings are recommended:

- current stable version of Android Studio,
- use embedded JDK (now compatible with JDK17+),
- use gradle wrapper.

See [BUILD_AND_RELEASE](BUILD_AND_RELEASE.md) for detail.

## Continuous Integration

// TODO: Add a Continuous Integration test to cover all unit tests and integration tests and UI tests service

## Star History

[![Star History Chart](https://star-history.dera.page/svg?repos=moneymanagerex/android-money-manager-ex&type=Date)](https://star-history.dera.page/#moneymanagerex/android-money-manager-ex&Date)
