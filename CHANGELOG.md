# Changelog

This project follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/spec/v2.0.0.html).
## [1.3.0] - 2026-12-07


### New

- list the entries of a playlist link

- track which playlist videos are selected

- mark playlist videos already in the library

- save each playlist in its own folder

- queue playlist videos as separate downloads

- choose videos from a playlist

- warn instead of refusing when a playlist may not fit


### Fixes

- open a youtube mix as the video it started from

- open the video list when a shared link is a playlist

- show why a shared link cannot be read

## [1.2.0] - 2026-12-07


### New

- tell you in a notification when a download fails

- let a download read its link and pick formats itself

- save a shared link in one tap

- say clearly why a link could not be read

- keep a short, private error line for failed downloads

- update the engine and retry what failed in one step

- build a bug report link with the error details filled in

- title a bug report with the site and engine version

- fix, copy or report a failed download in one place


### Fixes

- show the engine version right after an update or rollback

- say when a link is a playlist


### Under the hood

- turn the bug report into a form with the error details

- bundle yt-dlp 2026.12.06

## [1.1.1] - 2026-12-07


### Fixes

- install engine updates on android again

- say which check failed when an engine update fails

- keep the working engine when a new one does not start

- show which engine versions are on the phone


### Under the hood

- show the player, folders and 1.1 settings

- bump androidx.compose:compose-bom

- bump org.jetbrains.kotlin.plugin.compose

## [1.1.0] - 2026-12-05


### New

- download shared links from a sheet without leaving the app

- organize downloads into folders

- play saved audio and video inside the app

- continue each file where you stopped

- add a repeat button to the playback bar

- add speed, skip, sleep timer and rotation controls

- drag files into your own order

- show folders as cards you can play from

- show storage as one size you can clear

- add row icons and a meteor shower footer

- tell you when a new Perseid version is out

- ask about notifications when you first open Perseid


### Fixes

- skip to the next and previous file in the list


### Under the hood

- remove the arabic screenshot

- resolve the app theme in one place

- share the bottom sheet setup

- add media3 1.11.1 for in-app playback

- build playback extras with the platform bundle

- share the choice chip colors

- describe the single storage line

- rewrite the privacy page in plain words

## [1.0.0] - 2026-11-29


### Under the hood

- capture the app showcase

- present perseid and its apk

- add github social preview

- link the myownware footer

- recapture the light download queue

- remove contributor tool files

- remove planning notes and design captures

- remove component preview screen

- describe the shipped adaptive icon

## [0.5.2] - 2026-11-29


### Under the hood

- read native system bar appearance on android 11 and above

## [0.5.1] - 2026-11-29


### Fixes

- polish navigation, storage, and quality labels

- apply system bar icon appearance together

## [0.5.0] - 2026-11-29


### Fixes

- remove unused engine and transfer files

- keep audio when the first sample is before zero

- remove library fixtures after each run

- prune interrupted engine updates

- clean engine scratch after use


### Under the hood

- add instrumented quality coverage

- run ui tests on managed devices

- measure startup and library scrolling

- expand localized ui and privacy checks

- keep test artifacts out of git

- gate publishing on five android versions

- grant emulator access to the kvm device

- record contribution conventions

## [0.4.1] - 2026-11-28


### Fixes

- keep transfer job startup off the main thread


### Under the hood

- clean up contributor docs and screenshots

## [0.4.0] - 2026-11-28


### New

- redesign the download and saved media screens

- animate the perseid mark on android 12


### Improvements

- resolve the registered system font first

- initialize transfers after the first frame


### Fixes

- keep app text sans-serif on hyperos

- keep arabic media metadata readable


### Under the hood

- record the download and launch proposal

- capture v0.4.0 screens and device checks

## [0.3.1] - 2026-11-27


### New

- preview links automatically


### Improvements

- warm the engine and show metadata first

- keep the preview cache in app storage

- prefer visionos for youtube previews


### Fixes

- fall back when transfer scheduling fails

- forward scoped media request cookies


### Under the hood

- bundle yt-dlp 2026.11.23

- update wrapper to 9.9.3

- let dependabot report available updates

## [0.3.0] - 2026-11-22


### New

- remember theme and download defaults

- clear partial files from unfinished downloads

- complete the settings screen and offline notices


### Fixes

- keep version numbers readable in arabic


### Under the hood

- record settings storage and release follow-up

- describe cleanup and offline settings scope

- capture french and arabic settings screens

## [0.2.0] - 2026-11-22


### New

- persist saved media details for the library

- browse and manage saved downloads


### Fixes

- keep release notes focused on user changes

- group legacy maintenance commits under the hood

- keep fast search input in sync

- show finished files on android 10–13 without reopening

- improve action and dialog text contrast


### Under the hood

- capture french and arabic library states

## [0.1.0] - 2026-11-22


### New

- exclude app data from android backup

- add the perseid theme and reusable controls

- add the three destination shell

- add the adaptive icon and splash

- add version details and adjust title spacing

- preview queue controls and cancellation

- add french arabic and english app languages

- preview pasted and shared media links

- localize media selection labels

- add media type and quality selection

- save media through a foreground worker

- schedule downloads in fifo order

- persist pause and retry decisions

- validate http ranges before resuming

- recover interrupted merges and exports

- schedule transfers with android jobs

- bundle pinned yt-dlp for offline install

- verify and install manual updates


### Fixes

- explain instagram sign-in requirements

- narrow refused ranges at the saved offset

- ask before restarting after retries

- complete verified youtube engine rollout


### Under the hood

- add gpl-3.0 license

- add ignore and editor rules

- define project working rules

- record roadmap and architecture decisions

- describe the planned app

- add privacy security and contribution policies

- configure release note groups

- add issue and pull request templates

- add app icon artwork and palette

- bootstrap the android build

- add the compose application skeleton

- enforce quality checks and verify backup rules

- build and check pull requests

- schedule weekly dependency updates

- document the android build

- use the runner with the android sdk

- bump actions/setup-java from 6.2.0 to 6.3.0

- add light and dark emulator screenshots

- refresh shell and download controls screenshots

- add translated screenshots and download screen order

- add the bundled metadata extractor

- document privacy and add localized screenshots

- align preview options with kotlin formatting

- avoid boxing the shared link counter

- map preview formats to media options

- cover media selection with format fixtures

- add localized quality selection screenshots

- describe media selection defaults

- require english reports and messages

- record platform muxing decision

- record download core device verification

- record transfer scheduling decision

- record youtube recovery evidence

- derive versions from checked-out tags

- reuse checks and validate signing inputs

- describe verified apk installation

- record resume refusals in debug logs

- publish signed apk releases from tags
