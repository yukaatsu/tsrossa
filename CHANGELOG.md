# Changelog

## v2.0.0 (2026-12-07)

### Added
- **Bento Home Dashboard**: New Home screen built around listening data, featuring Top Albums, Recently Added, Featured Playlists, a Statistics shortcut card, and Quick Mix.
- **Listening Statistics Page**: Local playback stats tracking play counts, listening time, top tracks/albums/artists, and USB DAC usage with visual charts.
- **Quick Mix Generator**: Instant smart mix generator on Home based on your library, with options to refresh or save the generated mix as a permanent playlist.
- **Dedicated Albums & Artists Pages**: New catalog screens with smart primary-artist grouping (collaborations are indexed cleanly under the primary artist), sorting options, and both List and 2-Column Grid view toggles.
- **Modular Bottom Navigation Bar**: Customize 2 to 4 pinned tabs on the bottom navigation bar from Settings -> Navigation Bar (choose and reorder from Home, Songs, Folders, Playlists, Statistics, Artists, and Albums).
- **Global Search**: Unified search across Songs, Albums, Artists, Folders, and Playlists with in-place category filter pills and match counters.
- **Inline Synchronized Lyrics**: View synced lyrics right inside Now Playing by swapping the artwork area, plus a setting to keep the screen awake while lyrics are visible.
- **64-Bit Dynamics Compressor & Signal Path Inspector**: Added a 64-bit dynamics compressor to the DSP pipeline along with an interactive Audio Info / Signal Path sheet showing the live audio chain.
- **Hold-and-Swipe Multi-Selection**: Press and drag across song rows in multi-select mode to select contiguous ranges smoothly across Songs, Folders, Playlists, Albums, Artists, and Search.
- **Playlist Management Additions**: Explicit Create Playlist button on the Playlists overview, blurred collage collapsing hero header in Playlist Detail, and confirmation dialogs before deleting/clearing tracks or playlists.
- **Expanded Navigation Drawer**: Added Songs, Folders, Playlists, Statistics, Artists, and Albums to the sidebar Browse section, styled with dynamic Material You colors.
- **Markdown Changelog Viewer**: In-app Updates screen and update dialog now render Markdown release notes cleanly.

### Changed
- **Material 3 / Tonal UI Overhaul**: Updated surfaces, dialogs, frosted top headers, cards, and accent color palette generation across light and dark modes with two clean canvas modes (*Tonal M3* and *Album Artwork*).
- **Unified Now Playing Layout**: Standardized Now Playing into a single clean layout with an Apple Music-style audio quality badge, cleaner DAC name indicator, and refined spacing between artwork, title, seek bar, and controls.
- **Mini Player Refinement**: Moved the progress bar to the bottom edge of the mini player, refined swipe-up/swipe-down animations, and streamlined the dismiss gesture.
- **Icon-Only Play & Shuffle Controls**: Removed redundant "Play" and "Shuffle" text labels across Songs, Folders, Albums, Artists, Playlists, Search drilldown, and Quick Mix for a cleaner look.
- **Coherent Screen Transitions**: Unified forward and back drilldown animations across Albums, Artists, Playlists, Folders, Search, and Settings so headers and content move together smoothly.
- **Sorting Across All Catalog Pages**: Added consistent sort sheets (criteria + ascending/descending) to Albums, Artists, and Playlists alongside Songs and Folders.
- **Expanded Quick Mix Sheet**: Increased Quick Mix bottom sheet height so more tracks are visible without excessive scrolling.
- **Subtle Track Press Feedback**: Simplified track row press animation to a light tactile bounce.

### Fixed
- **USB DAC FLAC & High-Res Reliability**: Fixed UAC2 clock/altsetting negotiation hangs, silent playback on FLAC files with missing total frame metadata, and premature altsetting bit-depth downgrades; restored full bit-perfect PLL/URB fidelity and safe non-blocking USB detach handling.
- **Phone Speaker Coexistence**: Fixed an issue where system notifications and other apps stopped routing to the phone speaker while a USB DAC was attached (both in standby and during playback).
- **Background Playback & Notification Controls**: Fixed playback stopping after one track when the app was in the background, non-responsive Next button in the notification shade, missing notification album art, and the Play/Pause icon occasionally showing paused while audio was still playing.
- **App Termination Cleanup**: Swiping the app away from Recents now properly stops playback and releases the USB DAC.
- **Now Playing Stability & Gestures**: Fixed swipe-down freezes/crashes, background flashes during sheet open/close, stuck synchronized lyrics highlighting, and stutter when toggling lyrics.
- **Library Scrolling & Artwork Loading**: Eliminated scroll lag, sped up artwork loading during fast scroll, fixed low-res upscaled album covers on Home, and removed banding artifacts on dark blurred artwork.
- **Multi-Select & Playlist Creation**: Fixed drag-sweep selection hitting the wrong row offset, multi-select shifting list items downward, and creating a new playlist from selected tracks leaving the new playlist empty.
- **Back Navigation & Blink Fixes**: Fixed pressing Back from a Home-opened Album blinking to the full Albums list, pressing Back from a Home-opened Playlist landing on the Playlists overview instead of Home, and Global Search Album/Artist pills leaving the search screen instead of filtering in-place.
- **UI Polish Fixes**: Fixed missing pill backgrounds on the "Add" buttons in Settings -> Navigation Bar, clipped button tap ripples across tactile controls, touch bleed-through on overlay headers, and non-opaque overlay backdrops.

### Removed
- **Now Playing Theme Selector**: Removed the multiple Now Playing theme picker from Settings -> Appearance in favor of one unified player design.
- **OLED Black & Legacy Blur Canvas Options**: Removed the separate OLED Black mode and legacy backdrop options, keeping *Tonal M3* and *Album Artwork*.
- **Mini Player Next/Previous Buttons Setting**: Removed the toggle and Next/Previous buttons from the mini player to keep the compact bar clean.
- **Redundant Local Search Bars**: Removed duplicate local search bars inside Playlists, Albums, and Artists pages now that Global Search handles all categories.
- **Extra Non-Track Metadata Labels**: Removed unnecessary extra artwork/file labels so only track title, artist, and album are displayed cleanly.
