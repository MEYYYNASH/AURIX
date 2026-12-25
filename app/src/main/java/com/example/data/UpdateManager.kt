package com.example.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.LocaleHelper
import com.example.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLHandshakeException
import kotlin.coroutines.coroutineContext

/**
 * Editable release manifest endpoint for AURIX OTA updates.
 * Expected JSON format:
 * {
 *   "versionName": "1.8.3",
 *   "versionCode": 10803,
 *   "releaseDate": "2026-11-18",
 *   "apkUrl": "https://github.com/MEYYYNASH/AURIX/releases/download/v1.8.3/AURIX-v1.8.3.apk",
 *   "sha256": "...",
 *   "notes": ["..."],
 *   "releasePageUrl": "https://github.com/MEYYYNASH/AURIX/releases/tag/v1.8.3"
 * }
 */
const val VERSION_JSON_URL = "https://raw.githubusercontent.com/MEYYYNASH/AURIX/main/version.json"

const val DEFAULT_RELEASE_PAGE_URL = "https://github.com/MEYYYNASH/AURIX/releases"
const val APP_RELEASE_DATE = BuildConfig.RELEASE_DATE

data class RemoteVersionInfo(
  val versionName: String,
  val versionCode: Long,
  val releaseDate: String,
  val apkUrl: String,
  val sha256: String,
  val notes: List<String>,
  val releasePageUrl: String,
  val isMandatory: Boolean = false,
  val releaseTimestampMs: Long = 0L
) {
  val tagName: String
    get() = if (versionName.startsWith("v", ignoreCase = true)) versionName else "v$versionName"

  val formattedNotes: String
    get() = if (notes.isEmpty()) "" else notes.joinToString("\n") { "• $it" }
}

enum class UpdateStage {
  Idle,
  Checking,
  UpToDate,
  Available,
  Downloading,
  Verifying,
  Installing,
  Done,
  Error
}

enum class FailedOperation {
  None,
  Check,
  Download,
  Install
}

enum class UpdateMainAction {
  None,
  DownloadAndInstall,
  ResumeDownload,
  InstallVerifiedApk,
  OpenInstallSettings,
  RestartApp,
  Retry
}

enum class UpdateDownloadErrorKind {
  None,
  Http404ReleaseBuilding,
  NoInternet,
  Timeout,
  Server5xx,
  Generic,
  Custom
}

data class UpdateUiState(
  val stage: UpdateStage = UpdateStage.Idle,
  val installed: InstalledAppInfo,
  val installedReleaseDate: String = APP_RELEASE_DATE,
  val latestRelease: RemoteVersionInfo? = null,
  val subtitleMessage: String = "Over-the-air updates & release notes",
  val statusMessage: String = "Ready to check for updates",
  val progress: Float = 0f,
  val downloadedBytes: Long = 0L,
  val totalBytes: Long = 0L,
  val speedBytesPerSec: Long = 0L,
  val isPaused: Boolean = false,
  val canResumePartial: Boolean = false,
  val isValidatedReady: Boolean = false,
  val validatedApkPath: String? = null,
  val errorMessage: String? = null,
  val errorKind: UpdateDownloadErrorKind = UpdateDownloadErrorKind.None,
  val retryCooldownSeconds: Int = 0,
  val errorTimestampMs: Long = 0L,
  val requiresUnknownAppsPermission: Boolean = false,
  val lastFailedOperation: FailedOperation = FailedOperation.None
) {
  val isBusy: Boolean
    get() = stage == UpdateStage.Checking ||
      (stage == UpdateStage.Downloading && !isPaused) ||
      stage == UpdateStage.Verifying ||
      stage == UpdateStage.Installing

  val mainAction: UpdateMainAction
    get() = when {
      stage == UpdateStage.Done -> UpdateMainAction.RestartApp
      stage == UpdateStage.Error -> UpdateMainAction.Retry
      requiresUnknownAppsPermission -> UpdateMainAction.OpenInstallSettings
      stage == UpdateStage.Available && isValidatedReady -> UpdateMainAction.DownloadAndInstall
      stage == UpdateStage.Available && (isPaused || canResumePartial) -> UpdateMainAction.ResumeDownload
      stage == UpdateStage.Available -> UpdateMainAction.DownloadAndInstall
      stage == UpdateStage.Downloading && isPaused -> UpdateMainAction.ResumeDownload
      else -> UpdateMainAction.None
    }
}

sealed class VersionComparisonOutcome {
  data class UpdateAvailable(val release: RemoteVersionInfo) : VersionComparisonOutcome()
  data class UpToDate(val release: RemoteVersionInfo) : VersionComparisonOutcome()
  data class NewerInstalled(val release: RemoteVersionInfo) : VersionComparisonOutcome()
}

class UpdateManager(
  private val context: Context,
  private val scope: CoroutineScope,
  private val versionJsonUrl: String = VERSION_JSON_URL
) {
  companion object {
    private const val MIN_EXTRA_STORAGE_BYTES = 24L * 1024L * 1024L
    private const val FALLBACK_REQUIRED_BYTES = 75L * 1024L * 1024L
    private const val APK_FILE_NAME = "aurix_update.apk"
    private const val PART_FILE_NAME = "aurix_update.apk.part"
    private const val META_FILE_NAME = "aurix_update.apk.meta.json"

    private val SHA256_HEX_REGEX = Regex("^[a-f0-9]{64}$")

    val CURRENT_RELEASE_NOTES = listOf(
      "AURIX v2.18.1 — Download Mirror-Switch Fix, Smooth Monotonic Progress & Format Badge Contrast: Fixed downloads hanging on 'Switching stream mirror' with strict mirror-switch time budgets, tighter socket timeouts, skip-URL deduplication, and mid-stream range resume; stopped download progress from jumping backwards across retries and cleaned up status headings; ensured interrupted downloads always display a clear error banner instead of silently resetting; and fixed unreadable selected WEBM/M4A/MP4 badge contrast in the format selector",
      "AURIX v2.18.0 — HTTP 403 Download Fix, Slowed + Reverb & 10-Band EQ, Full Artist Pages, and Library Pinning & Sorting: Fixed YouTube HTTP 403 download errors with modern PoToken-free clients, Visitor ID, matched User-Agent/Origin headers, ALR stripping, and multi-client retry on resolved googlevideo URLs; added a switchable 5-Band / 10-Band EQ (31 Hz–16 kHz) plus real-time Slowed + Reverb, Nightcore, ±12 semitone pitch shift, speed, and room reverb presets; launched Full Artist Pages with Top Tracks, 15s previews, Albums & Singles discography, and Similar Artists; and added 1-tap Album & Smart Playlist pinning with persistent custom Track & Album sort orders",
      "AURIX v2.17.0 — ReplayGain Leveling, True Gapless, Fast Song Previews, Smart Auto-Playlists & Batch Tag Editor: Added Track/Album ReplayGain loudness leveling with ±12 dB preamp, anti-clipping peak limiter, and local ID3/FLAC/MP4 tag parsing alongside True Gapless playback and Skip Silence; upgraded Home Mixes with 2×2 mosaic artwork and instant 15-second song previews across Mixes and Trending charts; and introduced the Multi-Select Batch Tag Editor (with permanent local file embedding) plus behavioral Smart Auto-Playlists and a Custom Smart Rule Builder",
      "AURIX v2.16.0 — Dynamic Animated Artwork Gradients & App-Wide 120Hz Smoothness Overhaul: Upgraded the player interface across Radial Arc, Classic Glass, Liquid Glass, and Vinyl Turntable with silky GPU-accelerated animated background gradients derived from cached multi-stop album artwork palettes (eliminating wrong-color startup flashes); eliminated app-wide stutter across Home, Search, Library, Settings, and tab switches by removing per-frame glass shimmer recompositions and redundant real-time blur passes on scrolling cards; and isolated player clocks, arc scrubbers, and sound bars to pure draw-phase rendering for locked 120fps motion",
      "AURIX v2.15.0 — Free Vertical Scroll Mini-Player, Drag-Down Collapse & Settings Toggle: Upgraded the Mini-Player with free bidirectional vertical scroll — smoothly glide up 1:1 to expand Full Player or freely scroll down to close the Mini-Player with an instant 4-second Crystal Liquid Glass Restore pill; added matching free drag-down collapse from Full Player back to Mini-Player across all skins; and added an ON/OFF toggle button in Settings > Playback & Motion",
      "AURIX v2.14.0 — Permanent Audio Cover & Tag Embedding, Shared Cover Expand & App-Wide Telegram Spring Motion: Permanently embed HD album covers and ID3v2.3 / M4A / FLAC metadata tags (Title, Artist, Album, Year, Genre) directly inside local & downloaded audio files from Edit Track Info and Official Cover Finder while keeping raw audio frames untouched; added Telegram-style elastic overscroll pull-to-stretch and frosted sticky headers on Home and Search; added a GPU-composited Shared Cover Art Expand morph between Mini-Player and Full Player; and added smooth spring animations across sheets and dialogs",
      "AURIX v2.13.0 — Telegram-Style Scroll Morph, Elastic Pull Motion & Snappy Spring Transitions: Upgraded Album & Playlist detail screens with Telegram-style continuous hero cover shrink & fade that docks smoothly into a frosted sticky top bar with zero overlapping titles; added damped spring elastic overscroll pull-to-stretch across Album banners, artwork, and track lists; and tuned Library <-> Album navigation to crisp spring parallax push/pop transitions",
      "AURIX v2.12.0 — Fluid Mini-Player Swipe Gestures & Elastic Crystal Motion: Added responsive swipe-left (Next Track), swipe-right (Previous Track), and swipe-up-to-expand Full Player gestures on the Crystal Liquid Glass Mini-Player with cumulative touch-slop axis locking, elastic rubber-band drag physics, artwork vinyl tilt & parallax track transitions, Crystal Glass directional badges, a clean top grabber pill, and live 120Hz background shell scaling synced to the Now Playing expand transition",
      "AURIX v2.11.0 — Crystal Glass Across All Screens, Settings Category Pills, Batch Offline Lyrics & M3U Playlists: Unified Crystal Liquid Glass across Home, Search, Up Next Queue, and Lyrics; added horizontal Settings category filter pills; added concurrent Batch Offline Synced Lyrics downloading; and added offline .m3u / .m3u8 playlist import & export",
      "AURIX v2.10.0 — High-Quality Official Cover Studio, Song Selection, Find All & Existing-Cover Replacement: Upgraded Find Official Covers into an interactive Official Cover Studio supporting selectable cover quality tiers (Standard 600px, HD 1200px, and Ultra 3000px with automatic CDN fallback); choose individual songs to browse and preview multiple ranked iTunes & Deezer cover candidates with editable Title/Artist search, select multiple songs for batch matching, or tap Find All to update your whole library; works cleanly even on songs that already have cover art; and adds Browse & Pick HD Covers directly inside Edit Track Info",
      "AURIX v2.9.10 — Android 12+ Glass Overlay Crash Fix & Pill Contrast Polish: Fixed an immediate crash on Android 12+ when opening the Library Filter menu, Multi-Select action bar, or Create Album sheet caused by nested Haze blur layers; fixed duplicate touch modifier layering in Settings > Glass Style; and boosted frosted pearl-glass fill contrast on + Add local and selected filter pills so dark labels remain crisp over any backdrop",
      "AURIX v2.9.9 — Custom Liquid Glass Styles & Tints, Transparent Overlays & 60fps Motion: Redesigned every glass surface across Library Multi-Select, Filter Popover, Album Grid Cards, AURIX Studio Hub, Create Album Sheet, Cinematic Blue Options, and Radial Arc Popover so live artwork, video, and underlying UI clearly blur and shine through without dark seams or opaque fills; added user-customizable Glass Style (Clear, Frost, Smoked, Prism) and 7 Glass Tints (Auto, Crystal, Cyan, Violet, Rose, Amber, Emerald) with live preview in Settings > Liquid Glass & Blur and full .aurix backup support; and smoothed all overlay and card transitions on 60fps GPU-only layers with zero animated blur",
      "AURIX v2.9.8 — Liquid Glass Library Redesign, 500ms Multi-Select & 60fps Motion: Redesigned the Library screen with a persistent Select/Done orange pill, Filter & spinning Sync buttons, 56dp Search pill (16sp input), 50dp single-highlight sliding tabs across all 6 Library tabs, and a 3-column glass Album grid with + New album header; added top-right Crystal Liquid Glass Filter popover with dim scrim and 40ms staggered rows; enabled 500ms long-press multi-select with light haptic taps and a floating Queue/Like/Album/Remove bar above the 74dp Mini-Player and 70dp floating bottom nav; and enforced hardware-back hierarchy (menu -> selection -> exit), 48dp touch targets, first-load-only entrance motion (cubic-bezier(0.22,1,0.36,1)), and zero-animated-blur 60fps rendering",
      "AURIX v2.9.7 — Crystal Liquid Glass Library Multi-Select Action Bar: Upgraded the Library multi-select batch bar to true Crystal Liquid Glass by removing its heavy dark purple overlay so it syncs cleanly with Settings > System Liquid Glass & Blur (1–40dp blur & 5–80% opacity); redesigned the selected-count badge, Select All pill, close orb, and Queue / Like / Album / Remove action buttons as luminous frosted crystal glass capsules with crisp specular rims, 120Hz spring touch physics, reduced-motion support, and >=48dp accessible touch targets",
      "AURIX v2.9.6 — Buttery-Smooth 60fps Video Playback & Zero-Stutter AV Sync: Replaced periodic seek-flush video loops with a two-stage playback-rate drift sync engine (gentle ±4%–8% speed micro-nudges for minor drift with hysteresis deadband, reserving CLOSEST_SYNC seeks for big jumps/scrubs); added a 150 MB SimpleCache stream cache for remote MP4 loops and fast-start LoadControl buffering; disabled duplicate video decoding in the audio service and duplicate audio decoding on video surfaces; cached TextureView aspect transforms and added lifecycle pause/resume; and isolated live playback clocks into leaf composables across Cinematic Blue, Editorial Mono, Theater Cinema, Reels Stage, and Radial Arc",
      "AURIX v2.9.5 — True Crystal Liquid Glass & Blur Sync, Redesigned Glass Menus & Smooth Transitions: Synchronized Settings > System Liquid Glass & Blur (1–40dp backdrop blur & 5–80% glass opacity) accurately across every floating card, Mini-Player, Dock, segmented bar, popup menu, Studio & Queue sheet, and player overlay by removing opaque/milky alpha floors; redesigned the Library tools popover, Cinematic Blue options popover, and Radial Arc settings popover with 135° Crystal Liquid Glass specular rims, smooth spring corner-scale transitions, and reduced-motion/48dp accessibility support; and removed duplicate Repeat and redundant footer icons from Cinematic Blue options in favor of clean Share Lyric Card and Player Themes actions",
      "AURIX v2.9.4 — Automatic Official Cover Art & Lyrics Verification for Local Songs: After local songs without cover photos finish importing, AURIX automatically cleans titles, verifies real lyrics & official artist/title metadata via LRCLIB, downloads high-resolution official song artwork, and saves both the cover image and verified lyrics internally without extra permissions; includes batch Find Official Covers in Library and per-track lookup in Edit Track Info",
      "AURIX v2.9.3-beta.1 (Beta) — Redesigned Player Themes Picker & Live 16:10 Preview Stage: Rebuilt Player Themes with a persistent Sync app switch chip, a swipeable 16:10 real-theme mini-player stage with an opt-in Play/Pause demo (paused by default) and soft background color tinting, All / Video / Studio / Classic filter tabs with a single sliding highlight, an independently scrolling 3-column grid with top-edge fade and clean thumbnail+name cards (ring+gap selection & applied badge), and a thumb-reach Apply / Applied bottom bar respecting reduced motion and 48dp touch targets",
      "AURIX v2.9.2 — TikTok MP4 Video Downloads & 4 Dedicated Video Themes: Added true TikTok MP4 video downloading (saved offline + exported to Movies/AURIX) and audio-clock synchronized video playback exclusive to 4 video-enabled Now Playing themes: Cinematic Blue, Editorial Mono, plus 2 new video themes — Theater Cinema (16:9 widescreen cinema + live subtitle lyrics) and Reels Stage (9:16 edge-to-edge TikTok vertical video + floating rail)",
      "AURIX v2.9.1 — Liquid Glass Home, Unified Smart Search, Mini-Player & 3-Tab Now Playing: Redesigned Home with a Liquid Glass For You / Discover & Mixes switcher, Continue Listening hero banner, and Your Mixes shelf replacing the duplicated 2x2 Library shortcut grid; unified Search into one smart Liquid Glass bar that auto-detects keywords as well as YouTube & TikTok links with playlist analysis and download queue status; upgraded the floating Mini-Player with horizontal track-swipe cues and unified iOS 26 Liquid Glass dock spacing; and upgraded Now Playing with a 3-tab Player | Lyrics | Queue header and embedded Up Next Queue reordering, swipe-to-remove, and DJ Auto-Mix controls",
      "AURIX v2.8.9 — App-Wide Declutter, Touch-Target Fixes & Stable 4-Skin Studio Now Playing: Promoted the 4-skin Studio Now Playing experience (Noir Poster, Liquid Glass, Cassette, Swiss Editorial) with 60fps Canvas/graphicsLayer isolation and skin-matched Studio Control Sheet to stable release; removed the redundant Home top-bar skin picker and duplicate Discover tab quick-playlist grid while renaming Community & Mixes to Discover & Mixes; deduplicated Settings quick-launch chips and Backup/Studio cards; grouped the 12 Player Themes into Studio Collection and Classic & Lyric Collection; replaced Library's duplicate Spotify sparkle icon; and enforced >=48dp accessible touch targets across Library, Home, Settings, Floating Mini Lyrics, and Desktop Studio",
      "AURIX v2.8.8 — App-Wide Declutter, Touch-Target Fixes & 4-Skin Studio Now Playing: Promoted the 4-skin Studio Now Playing experience (Noir Poster, Liquid Glass, Cassette, Swiss Editorial) with 60fps Canvas/graphicsLayer isolation and skin-matched Studio Control Sheet to stable release; removed the redundant Home top-bar skin picker and duplicate Discover tab quick-playlist grid while renaming Community & Mixes to Discover & Mixes; deduplicated Settings quick-launch chips and Backup/Studio cards; grouped the 12 Player Themes into Studio Collection and Classic & Lyric Collection; replaced Library's duplicate Spotify sparkle icon; and enforced >=48dp accessible touch targets across Library, Home, Settings, Floating Mini Lyrics, and Desktop Studio",
      "AURIX v2.8.8-beta.7 (Beta) — Clean Studio Control Sheet & 60fps Lag Elimination: Consolidated the top-right Studio skin cycler into a clean 3-slot header ([Back] [Player|Lyrics] [Menu]) with long-press quick-cycle; replaced the plain dark cycling dropdown menu with a skin-matched Studio Control Sheet offering 1-tap Skin & Noir Accent swatches, direct Speed pills (0.75x–1.5x), Sleep Timer presets, and an EN / ខ្មែរ toggle; and eliminated UI lag by stopping root-level spectrum/position collection during Studio playback, isolating timestamps/lyrics to 1Hz leaf composables, pushing waveform/reel/marquee/VU motion strictly into graphicsLayer and Canvas draw phases, and replacing Liquid Glass's full-screen 140px RenderEffect blur pass with pre-feathered aurora gradients",
      "AURIX v2.8.8-beta.6 (Beta) — Studio Now Playing Stability & Skin-Cycle Fix: Fixed the runtime crash and skipped skin transitions when cycling between Noir Poster, Liquid Glass, Cassette, and Swiss Editorial by replacing cyclic sealed-interface initialization with an explicit exhaustive skin cycle and lazy entries lookup; stabilized host callbacks across 60fps playback updates and isolated swipe-down dismissal from scrolling synced lyrics; and hardened Noir Poster difference-blend typography layers, font-scale headline sizing, and Swiss Editorial rotated title layout bounds",
      "AURIX v2.8.8-beta.5 (Beta) — 4-Skin Studio Now Playing Redesign (Noir Poster, Liquid Glass, Cassette & Swiss Editorial): Launched four switchable Studio Now Playing skins integrated with Media3, DataStore skin/accent persistence, Palette bitmap extraction, Kantumruy Pro Khmer typography, 0.88x press scale haptics, swipe-down dismiss, double-tap favorite, and synced lyrics: Noir Poster (film grain, B&W glitch cover, difference-blended Anton title, marquee tape strip, 64-bar waveform, ring play disc & Red/Lime/Ice Blue/White accent cycle); Liquid Glass (drifting aurora blobs, Android 12+ RenderEffect frosted capsules, 6s light-sweep squircle & glowing gradient seeker); Cassette (Canvas shell with spinning dynamic tape spools, Permanent Marker label, VT323 green LCD + analog VU needle, radio TickDial & latched mechanical keys); and Swiss Editorial (paper #F2EFE8 hairline grid, Space Grotesk tabular clock, B&W cover + vertical seek ruler, orange-underlined lyrics & inverted 5-cell control deck)",
      "AURIX v2.8.8-beta.4 (Beta) — Redesigned Cinematic Blue Controls, Clean Player Theme Picker & Conveyor Lyric Wave: Replaced Cinematic Blue's cramped right-hand pill stack with a floating horizontal frosted-glass transport capsule (hero luminous Play/Pause orb, Track Skip, Repeat, and Khmer Translate) paired with full-width lyrics and inline Heart/Queue actions; redesigned the Player Themes sheet with edge-to-edge art previews and spring animations; and upgraded lyric transitions to a continuous 3-slot upward conveyor with vertical Gaussian buoyancy",
      "AURIX v2.8.8-beta.3 (Beta) — Crisp Khmer Typography, Smooth Lyric Sweep & Dedicated Khmer Release Notes Dialog: Added a dedicated Khmer Release Notes modal dialog detailing v2.8.8-beta.2 updates (Radial Arc polish, ordered beat-reactive red zone arc ticks, and bug fixes) accessible from Settings, Release Notes, and What's New; fixed blurry Khmer lyrics/titles across Cinematic Blue & Radial Arc using bundled Khmer fonts with clean contrast, zero blur, and 0sp letter spacing; and eliminated per-word zoom scaling in favor of a butter-smooth non-overlapping horizontal lyric sweep",
      "AURIX v2.8.8-beta.2 (Beta) — Fluid Karaoke Word Wipe, Ordered Beat-Reactive Arc Ticks & Queue Drag Fix: Replaced jittery text-reflow lyric scaling with a zero-reflow FlowRow horizontal karaoke gradient wipe, subtle GPU lift/glow, and smooth upward conveyor transitions; added ordered sequential beat-reactive arc tick bouncing synced to live audio spectrum & BPM along the curved dial; and fixed Up Next queue drag-to-reorder ghosting, bleed-through, and interrupted drag gestures",
      "AURIX v2.8.8-beta.1 (Beta) — Cinematic Blue Beta & Radial Arc Redesign: Added 4 adaptive color mood presets (Periwinkle, Cover Auto-Tint, Noir Silver, Warm Sunset) with smooth color grading transitions; Dual-Layer Poster Focus cover framing; zero-permission Photo Picker custom cover photos alongside looping video backgrounds; Gyroscope 3D cover parallax with subtle 35mm cinema grain; beat-reactive curved rim gleam and playhead halo pulse; tap-to-seek synced & next karaoke lyrics; tap/swipe-up footer to open Up Next Queue; 1-tap Share Lyric Card in the frosted menu; and the redesigned AMOLED Radial Arc player with floating cover art and animated audio bars",
      "AURIX v2.8.7 — Cinematic Blue Lyric-Video Player Skin: Added a new full-screen 9:16 Korean lyric-video inspired skin (Cinematic Blue / K-LYRIC) featuring cool periwinkle & steel-blue color grading, a giant curved sharp top photo/video stage with soft drop shadow melting into a blurred deep-navy lower stage, an interactive concentric radial ruler dial where every 5th tick is longer and scrolls smoothly with playback, an inner playhead arc with glowing dot and rotated tangent timestamps, Outfit karaoke lyrics with ~1.7x sung-word swell and soft-blurred next line, 4 right-edge frosted stadium control pills (Heart, Rewind, Pause, Fast-Forward), minimalist bottom-left Artist/Title footer, and a top-right frosted menu with Speed, Repeat, Volume, and Load Video Background",
      "AURIX v2.8.6 — Seamless Full-Bleed Cover Melt & Showcase-Matched Radial Arc Lyrics Skin: Eliminated the horizontal bottom cover-edge seam in Full-Bleed Immersive and Radial Arc Now Playing skins using smooth alpha-masked gradient dissolving; refined the Radial Arc Lyrics player skin to match the editorial showcase with a 60-tick curved dial + glowing playhead dot, edge-safe header spacing, hero 26sp word-glowing lyrics, right-edge vertical Favorite/Queue/EQ glass rail, and spacious bottom track metadata",
      "AURIX v2.8.5 — Radial Arc Lyrics Player Skin & Living Crystal Liquid Glass (ដំ កញ្ចក់) Animations: Added the Radial Arc Lyrics Now Playing skin featuring an edge-to-edge album cover palette melt, interactive scrubbable curved radial tick-mark dial with beat pulse, word-by-word glowing synced lyrics with inline Khmer subtitles, and minimal translucent edge controls; plus a shared root Crystal Liquid Glass shimmer sweep, diagonal caustic touch ripple on press, animated Settings Liquid Glass orb preview, and animated focus rims across Library, Home, Search, and Settings",
      "AURIX v2.8.4 — 120Hz Crystal Liquid Glass Tactile Touch Animations: Added silky GPU-accelerated spring squish, organic bounce-back, luminous crystal specular touch bloom, subtle haptic ticks, and smooth animated tab pill transitions when tapping or pressing across Library, Home, Search, Settings, quick-launch tiles, song rows, and Up Next queue cards while honoring Reduced Motion and 48dp accessible touch targets",
      "AURIX v2.8.3 — Crystal Liquid Glass (ដំកញ្ចក់) Default Design, Universal Lyrics & Up Next Queue Fix: Made translucent frosted Crystal Liquid Glass the default finish across Library, Home, Search, Settings, floating cards, pills, search bars, segmented rails, Mini-Player, and dock—all synced live to Settings > System Liquid Glass & Blur (0–40dp backdrop blur & 5–80% glass opacity); fixed Up Next queue swipe-to-remove bleed-through and overlapping song rows with high-contrast Crystal Liquid Glass cards; and expanded automatic lyrics matching and fallback across YouTube, TikTok links, imported Spotify/Apple Music/Deezer/SoundCloud playlists, and local tracks on every player skin",
      "AURIX v2.8.2 — TikTok Link Audio & Song Downloader: Paste or share any TikTok link (including vt.tiktok.com / vm.tiktok.com short links, video, photo, and sound URLs) in Search > Link to automatically expand redirects, preview cover art and track info, stream audio instantly, or download original TikTok MP3 / HD audio directly into My Songs & Music/AURIX with YouTube full-track matching fallback",
      "AURIX v2.8.1 — Khmer (ខ្មែរ) Lyrics Translate on Every Player Skin & Spinning Vinyl Record Animation: Fixed missing ខ្មែរ Translate button and inline Khmer lyrics subtitles across all 7 Now Playing skins (Pop Sticker, Full-Bleed Immersive, Arc Halo, Vinyl Turntable, Editorial Mono, Classic Glass, and Sideways Landscape) for both synced and plain lyrics with exact line matching; added a physics-driven Spinning Vinyl Record animation with smooth motor spin-up/coast-down inertia, playback-speed responsiveness, world-fixed studio light reflection, spinning album-art center label, and a spring-animated tonearm that tracks song progress",
      "AURIX v2.8.0 — Live All-Language to Khmer (ខ្មែរ) Lyrics Translation: Replaced the sample preview with a real multi-language auto-detecting Khmer lyrics translator supporting English, Korean, Japanese, Chinese, Thai, Vietnamese, Lao, Burmese, Spanish, French, Russian, Arabic, Hindi, Indonesian, and 130+ languages when Translate is enabled in Settings > Lyrics or via the Lyrics ខ្មែរ pill; features per-script grouping for mixed-language songs (e.g. K-Pop/J-Pop/Thai + English), exact 1-to-1 synced line alignment, persistent offline disk cache, and 1-tap offline retry with zero API keys or sign-in required",
      "AURIX v2.7.9 — Lyric Video Song Audio, Exact 10–30s Custom Length & Live Render ETA: Muxed the actual song's audio track (MP3, FLAC, WAV, M4A, OGG/Opus, downloaded & streaming tracks) with smooth fade-in/fade-out directly into exported MP4 lyric videos; fixed hardware encoder frame drops using EGL synthetic 24fps presentation timestamps so 10–30s clips export at their exact full duration locked in sync with vocals; added a custom 10–30s Video Length slider & quick presets (10s, 15s, 20s, 30s); and added a live render progress bar with real-time estimated time remaining (EN + ខ្មែរ)",
      "AURIX v2.7.8 — Complete Light/Dark/AMOLED Theme Consistency: Fixed all mismatched dark cards and bottom sheets so Studio Hub, Library Cleaner, Media Output, Settings App Update card, Release Notes / What's New sheets, Custom Accent picker, Developer Custom Lyrics manager, and all player modal sheets (Queue, Equalizer, Crossfade, Sleep/Speed, Skin Picker, Song Details, Edit Track Info) strictly follow AURIX's active Light, Dark, or AMOLED theme with crisp contrast and dynamic accent colors instead of being forced dark by the phone's system theme",
      "AURIX v2.7.7 — Real-Time Inline Khmer Lyrics Translation: Added inline Khmer (ខ្មែរ) lyrics translation rendered directly underneath every synced lyric line in lockstep with karaoke playback, live Now Playing lyric preview, and your selected Khmer lyrics font (Kantumruy Pro / Koulen / Noto Sans Khmer); added a 1-tap Khmer translate toggle pill on the Lyrics screen, a global switch in Settings > Lyrics, and smart Khmer-script detection to skip already-Khmer lines (sample preview mode active until Firebase AI Logic is enabled)",
      "AURIX v2.7.6 — AURIX Studio Hub, Hold-to-Quick-Action Glass Dock, Dynamic Blur/Opacity Sliders, .aurix Backup, Library Power Upgrade & A-B Loop: Added dynamic Liquid Glass Backdrop Blur (0–40dp) and Glass Opacity (5–80%) sliders with live preview synced across every floating bar, card, and Desktop Studio Mode; upgraded the floating bottom dock with 1:1 finger-tracked drag lens, press-hold magnification, and 380ms long-press Quick-Action menus; launched the unified AURIX Studio Hub unlocking Lyrics Sync Studio for all users alongside Lyric Cards/Clips, Cover Art Studio, re-wired Widget Studio, Recap, Insights, and EQ; added zero-permission .aurix local backup & restore; upgraded Library with Artists & Folders tabs, Multi-Select batch bar, and A–Z fast scroller; added Now Playing A–B Loop vocal practice mode; and introduced one-tap Performance Mode with streamlined Settings",
      "AURIX v2.7.5 — True Liquid Glass Navigation & Live-Blur Mini-Player: Fixed real-time optical backdrop blur so both the floating bottom navigation island and floating Mini-Player genuinely blur live scrolling content at 28dp; upgraded both bars to iOS 26 Liquid Glass optics; added swipe-up on Mini-Player to open Now Playing; and enriched the near-black #07060D backdrop with electric purple & cyan ambient light glows",
      "AURIX v2.6.1 — Redesigned Morph Mini-Player Dock & 120Hz Liquid Water-Suction (ទឹកស្រូបចូល) Outside-Tap Auto-Close: Decoupled the 4 navigation tabs (Home, Search, Library, Profile) from a dedicated 5th rightmost AURIX Vinyl Mini-Player Pod with a live 360° circular progress arc; added 2-stage non-blocking Outside-Tap, Outside-Scroll, Downward-Drag, and System-Back auto-close with anisotropic liquid teardrop funnel physics, a Canvas metaball water tether (ខ្សែទឹកស្រូបចូល), and conservation-of-mass vinyl splash ripple rings; added a 1-tap Quick-Tab & Track Transport header inside the floating sheet plus horizontal drag-scrubbing (ទាញ) across all custom navigation styles",
      "AURIX v2.6.0 — 7 Customizable Navigation Bar Styles & Morphing Mini-Player Dock (Video Edition): Added 5 new customizable Navigation Bar styles in Settings > Navigation Bar Style (Morph Mini-Player Dock, Color Expanding Pill, Mono Split Capsule, Center Studio Dock, and Modular Bubble Dock alongside Liquid Glass Lens and Liquid Frosted Split); introduced the video-inspired Morph Mini-Player Dock that smoothly splits and morphs the 4-tab bar into circular quick-tab orbs, an inline spinning-vinyl Mini-Player pill with live play/pause badge, and a spring-animated 4-mode Music Feature Card (Hi-Res Live Flow, Chill & Lo-Fi Pause, Pure Bass Focus, and Floating Lyrics & Standby)",
      "AURIX v2.5.4 — Zero-Allocation GPU Lens Layer & Unified 120Hz Click/Drag Engine: Moved the Liquid-Glass lens into its own hardware-accelerated graphicsLayer (translationX, scaleX, scaleY) with zero per-frame Shader/Brush/clipPath allocations, unified touch-down and release settling into a single continuous withFrameNanos spring loop (zero Animatable handoff or coroutine restart stutter), and streamlined top-level tab crossfades so clicking or dragging (ទាញ) on the navigation bar is 100% stutter-free",
      "AURIX v2.5.3 — 1:1 Finger-Locked Drag (ទាញ), Instant First-Frame Hold & Zero-Jank Click Settle: Upgraded Liquid-Glass and Liquid-Blur navigation bars to direct 1:1 pointer-locked drag tracking (zero spring lag behind finger), eliminated the 1-frame initial hold delay, moved tab label color tinting strictly to the GPU draw phase (zero text layout or font-weight recomposition), and gave the lens settle spring a 2-frame head-start before mounting heavy destination screens for 100% butter-smooth click, hold, and drag (ទាញ)",
      "AURIX v2.5.2 — Dynamic Color Navigation Icons, Proportional Click/Hold Scale & Instant 120FPS Drag (ទាញ): Bound active bottom navigation icons, labels, lens rim, and glow directly to the app's live Dynamic Color (MaterialTheme.colorScheme.primary across Album Art Material You & Accent Color palettes); calibrated active icon scale (+12% active, +4% hold on 22dp base) and subtle capsule pickup so icons never appear oversized on click or hold; and eliminated click/hold/drag (ទាញ) lag with 1400-stiffness finger-locked drag tracking, center-relative lens grab, and zero settle-job restarts",
      "AURIX v2.5.1 — Locked 120FPS Optical Liquid-Glass Navigation Bar & System/App Theme Harmonization: Rebuilt the Liquid-Glass bottom navigation bar on a single frame-locked withFrameNanos spring physics loop with zero per-frame Compose recompositions and zero self-blurring RenderEffect lag; replaced muddy self-blurring gradients with true optical glass (Haze backdrop refraction, convex top specular arc, 1dp diagonal rim, and crisp RGB lens meniscus dispersion); and added automatic App Theme (System) color & light/dark/AMOLED harmonization across the navigation bar, glass cards, and manual accent palettes",
      "AURIX v2.5.0 — Liquid-Glass Lens Bottom Navigation Bar (5 Glass Themes, Chromatic Refraction, 0–40px Blur Slider & Spring Physics): Redesigned the floating pill bottom navigation bar (92% width up to 380dp, 68dp height, 40dp radius, 6dp inner padding, 18dp above safe area) with a reactive 34dp-radius glass lens that grows to 1.2x while held, scales the whole bar (1.035x wide, 1.06x tall), stretches with velocity and rubber-bands at the ends, carries across tabs on flick, bends edge light with RGB chromatic dispersion, lifts 24dp 1.8dp-stroke outline icons by 3dp (+25% scale) based on lens proximity, supports left/right keyboard arrows, and includes 5 0.8s-morphing themes (Ocean, Sunset, Aurora, Midnight, and Sakura with dark plum icons) plus a 0–40px glass blur slider",
      "AURIX v2.4.9 — Samsung Galaxy Lock Screen Media3 Integration, 1:1 Lock-Screen Album Art Loader, Live Lock-Screen Favorite & Repeat Actions, Redesigned Trending Music & Lyrics Tag Polish: Upgraded MediaSessionService with AurixSessionBitmapLoader (center-cropped 512x512 square album art, embedded local ID3 cover extraction, and zero-blank fallback for Samsung One UI Lock Screen, AOD & notifications), live Lock Screen Favorite (Heart), Repeat, and Media Output buttons, cold-start lock-screen & Bluetooth headset playback resumption, a redesigned frosted-glass Trending Music section with directional category transitions, and glare-free Lyrics tags",
      "AURIX v2.4.8 — Redesigned AURIX Now Playing Widget Family (5 Sizes × 10 Distinct Styles) & Now Playing Controls Bar Polish: Redesigned the AURIX Now Playing widget studio across 5 standard grid sizes (Small 2×2 155×155, Compact 4×1 329×72, Medium 4×2 329×155, Lyrics 4×2 329×155 with 3-line prev/current/next highlight, and Large 4×4 329×345) and 10 structurally unique styles (Ring, Frost, Light, Night, Vinyl, Pixel, Paper, Aurora, Mono, Neon) plus an interactive 5×10 HTML widget gallery; and cleaned up the Now Playing bottom utility bar so Open Controls never wraps vertically",
      "AURIX v2.4.7 — Auto-Play on Bluetooth/Wired Connect, Floating Mini Lyrics (PiP Pill), 10s Animated Video Lyric Exporter (MP4), Smart Library Cleaner & Post-Update Fix: Added optional Auto-Play on Bluetooth & Wired (ខ្សែ) headphone connection in Media Output; introduced a draggable in-app Floating Mini Lyrics (PiP Pill) overlay with live karaoke fill while browsing Home, Search, or Library; added a 10-second Animated Lyric & Spinning Vinyl Video Clip Exporter (1080p H.264 MP4) alongside PNG Story posters; added the Auto Duplicate & Missing-File Smart Library Cleaner with startup hygiene check; and fixed post-update same-version timestamp detection so installed releases immediately show Up to Date (EN + ខ្មែរ)",
      "AURIX v2.4.5 — Media3 Lockscreen & Notification Controls, Bluetooth & Wired Headphones Media Output + Dynamic Island Live Capsule: Integrated full Media3 MediaLibrarySession lockscreen and notification controls (play, pause, wrap-around previous/next track skip, seek bar, and Media Output quick action without unlocking); added real-time Bluetooth & wired headphones (3.5mm / USB-C ខ្សែ) output detection showing connected headphone names on the Mini-Player, Now Playing pill, Media Output Switcher sheet, and status notifications with per-route Auto-EQ; and introduced the morphing AURIX Dynamic Island top capsule for headphone connections, live song/playlist downloads, and app updates (EN + ខ្មែរ)",
      "AURIX v2.4.4 — 5 Flagship Upgrades (Shareable Lyric Stories, Audio Pro Suite, Offline Playlist Downloads & Track Editor, Monthly Recap Story, Settings Search & Driving Mode): Added 9:16 Story & 4:5 Feed Lyric Poster export with new Liquid Glass and Vinyl themes (EN + ខ្មែរ); launched Audio Pro Suite with zero-permission Bluetooth/Headphones/Speaker auto-EQ switching, Loudness Normalization across local & YouTube streams, and a 15-second smooth ease-out Sleep Timer fade-out + Bedside Standby sleep control; added One-Tap Download All on playlists & mixes with Wi-Fi-only toggle, offline storage cap, and a Local Track Info & Cover Art Editor; introduced the 4-slide Monthly AURIX Recap Story with 1080x1920 PNG sharing in Insights; and added live bilingual Settings Search, Quick Launch shortcuts, and high-contrast full-screen Driving Mode",
      "3D Onboarding Orbi App Icons, Cleaner First-Page Onboarding & Smooth Dark-Glass Transition (v2.4.3): Applied the 3D onboarding Orbi design to the default AURIX launcher icon, all 5 selectable Orbi App Icons (Classic, Midnight, Ember, AMOLED, Pearl — keeping all existing icon roles, functions, and sizes), splash screen, and widget icon; redesigned Slide 1 into a cleaner floating 3D Orbi hero with a sleek Liquid Glass pill search bar, required favourite song pick to unlock Next (Skip removed), auto-save to Love with one-tap un-love, and synced LRCLIB lyrics preview; replaced the onboarding finish flash with a silky dark-glass 3D Orbi handoff into the full music app; fixed onboarding to show only on first open",
      "Interactive Liquid Glass Onboarding, Procedural Demo Audio & Bilingual EN/KM Experience (v2.4.2): Rebuilt the first-launch onboarding into a 4-slide, swipeable 120Hz dark liquid-glass intro with Sora & Noto Sans Khmer typography, live YouTube + local phone search preview, karaoke-filled synced lyrics with an opt-in procedural synth/audio engine, live Accent Color & Backdrop personalizer wired directly to app settings, animated Orbi mascot orb, and a circular gradient AURIX finish reveal",
      "Locked 120FPS Motion & Fluid Mini-Player Continuity (v2.4.1): Enabled native 120Hz/highest display refresh rate mode, eliminated root recomposition storms & layout-phase frame drops during playback and transitions, moved Mini-Player slide-up & full-screen scale-down handoff strictly to GPU graphicsLayer (zero per-frame pill blur or layout thrash), isolated live progress ring & Orbi beat spectrum into tiny leaf composables, and downsampled ambient cover-art backdrop blur for silky-smooth 120FPS performance",
      "Smart Playlists, DJ Auto-Mix & Live Up Next Queue (v2.4.0): Added deterministic auto-generated Smart Playlists by Mood, BPM, and Top Artist with harmonic BPM-matched DJ Auto-Mix beatfade transitions (2–6s equal-power crossfades) and a redesigned live Up Next Queue drawer featuring smooth drag-to-reorder handles, swipe-to-remove gestures, per-transition BPM match badges, and one-tap BPM Sort",
      "Liquid Glass Segmented Tabs with Smooth 120Hz Spring Physics & Crash Fix (v2.3.3): Replaced Search source switch, Home filter chips, Settings theme picker, and Library tabs with physics-driven Liquid Glass segmented controls (white glass pill thumb, specular highlight, speed-reactive shadow, flick inertia, cross-tab haptics, Noto Sans Khmer support, TalkBack Role.Tab semantics, and Android 12+ Haze backdrop blur); fixed Android 12+ startup crash with explicit Haze backdrop styling and rebuilt drag tracking on a continuous frame-locked spring loop with a hardware-isolated thumb layer, soft edge rubber-banding, and zero frame stutter",
      "Redesigned Compact Album Studio, Single-Download Fix & Material You Dynamic Theme (v2.3.2): Redesigned the Album screen and Library album cards with a compact centered cover & peeking spinning vinyl disc, cover-harmonized palette accents, breathing aurora backdrop, sticky frosted top bar, slim frameless track rows, and spring-animated controls; fixed single-song downloads so downloading 1 track saves directly to My songs without auto-creating an 'Unknown Album'; plus live Album-Art Material You theming via Palette API and cache-bypassing network JSON update checking",
      "Crisp High-DPI Artwork Pipeline, Vinyl Widget Style & Resizable Now Playing Widget (v2.3.1): Refactored the UI artwork loading pipeline with explicit high-density resource flags, ARGB_8888 decoding, FilterQuality.High rendering, and disabled downsampling for crisp covers on high-DPI displays; added the tactile 'Vinyl' widget style, introduced the resizable 'AURIX Now Playing' widget (3 sizes x 10 WCAG 4.5:1 verified styles with Material You Light/Paper theming & zero background polling when paused or screen off), and replaced Settings > Widgets with a unified interactive preview & toggle studio",
      "5 Glass Widget Styles & Per-Widget Configurator (v2.3.0): Redesigned AURIX Music (4x2), AURIX Lyrics (4x2), AURIX Cover (2x2), and AURIX Mini (2x2) widgets with 5 distinct glass styles (Frost Pill, Orb, Smoked Neon, Light Frost, Poster Glass), automatic WCAG 4.5:1 cover-luminance contrast, independent per-widget style persistence by appWidgetId, instant setup & long-press Reconfigure picker with live previews and optional 'Apply to all widgets', plus real widget picker previews across Android 12–15+",
      "Redesigned Widgets, Real Picker Previews & Standby Overhaul (v2.2.0): Redesigned AURIX Music (4x2) and AURIX Lyrics (4x2) home screen widgets plus new AURIX Cover (2x2) and AURIX Mini (2x2) widgets with Glass, Color, and Mono styles in Settings, extracted ambient album glow, 24% rounded cover art, real static picker previews (Android 12–15+), and refreshed Standby Mode with Mint default mood and Split/Poster/Lyrics layouts",
      "Proportional Widget Lyrics & Reliable Release Verification (v2.1.6): Calibrated Home Screen Lyrics widget text sizes and launcher column widths for balanced 1:1 proportions across Small, Wide, and Large widgets (plus live preview); fixed OTA release APK SHA-256 verification against GitHub Release checksum assets so updates download and verify cleanly",
      "Bundled Full-Unicode Khmer Fonts & Redesigned Glass Widgets (v2.1.5): Replaced missing-glyph placeholder fonts with real full-Unicode Khmer & Latin .ttf fonts (Dangrek for titles, Kantumruy Pro, Koulen, Noto Sans Khmer for lyrics & UI, Outfit & Inter for English) across the entire app and all Home Screen widgets; fixed Khmer accent/header line-height clipping; redesigned Music & Lyrics Home Screen widgets with full-width header/footer, exact 1:1 text alignment matching the accent bar, tinted aurora glass pills, and cosmic midnight colors",
      "Standby Bedside & Charging Screen + Clean Bilingual Update Error Handling (v2.1.4): Redesigned Standby Mode with 10 clock styles (Thin, Bold, Minecraft 5x7 pixel blocks, LED Dots, Flip Cards, Neon Orbitron, Serif Playfair, Round Fredoka gradient, Stack, Outline) & 12h/24h toggle, 5 color moods (Auto cover palette lerp, Lo-fi, Sunset, Mint, Mono) with drifting radial blobs, 3D Gyro Parallax (up to 14° tilt with moving glare & auto-recentering neutral point), Khmer date + mood + battery % chips, 17-segment progress bar, burn-in pixel drift & 2-minute auto-dim, plus localized EN/KM APK update download error messages with a 30-second Retry countdown when a new release is still building (HTTP 404)",
      "Khmer Lyrics Font Picker, Dangrek Titles, Active-Only Lyric Animation & Restored Home Carousels (v2.1.3): Restored all Home Screen and Music Insights song carousels by default; refined the Home Screen Lyrics widget layout so the accent bar aligns cleanly beside the active lyric line without overlapping the side frame; restricted lyric transitions so only the currently displayed lyric line animates while upcoming lyrics remain static across widgets, in-app lyrics, and Standby Desk Clock; added a Khmer Lyrics Font selector in Settings > Lyrics (Kantumruy Pro, Koulen, Noto Sans Khmer) plus Dangrek for Khmer song titles with equalized visual glyph height when English and Khmer appear together",
      "Clean Now Playing Lyrics View & Collapsed-By-Default Sections (v2.1.2): Cleaned up the Now Playing top header and Lyrics reading view by moving Standby Desk Clock, Orbi Companion, and Edit Lyrics into the 3-dots Song Details menu (⋮) and keeping only the minimal Share button on the Lyrics screen",
      "Modified Official Orbi Logo Companion, Beat-Reactive Ring & Shareable Sticker Card (v2.1.1): Orbi Mini-Companion now uses AURIX's official tilted planet & 3D split orbit ring logo modified with reactive mood accessories (Lo-fi headphones, Phonk cyber shades, Late-Night sleepy moon, Romantic heart glow, Party star spark) and live beat-reactive ring pulsing; synced 6 unlockable themes with the 5 official Orbi App Icons (Classic, Midnight, Ember, AMOLED, Pearl) + Prismatic with 1-tap 'Apply as App Icon'; added interactive Mood Sticker preview chips, mini Orbi badge in Standby Desk Clock, and shareable Orbi Mood & Music DNA Sticker Card PNG export",
      "Orbi Companion, Standby Desk Clock & Cover Blur Studio (v2.1.0): Interactive Orbi Mini-Companion reacts to your music & time of day with unlockable themes from Music Insights milestones, full-screen OLED Standby Desk Clock Player with spinning vinyl/cover art & live synced lyrics, and Cover Blur Studio with 6 curated palettes, blurred artwork backdrop, Minimal/Editorial/Monogram typography & 1-tap Auto 2×2 collage",
      "Widget Photo Picker, Smooth Widget Animations & Clean Lyrics UI (v2.0.4): Fixed Photo Picker decoding for HEIC/AVIF and single-use gallery URIs with automatic zero-permission fallback, fixed Home Screen Lyrics widget animations using Binder-safe RGB_565 & Khmer bitmaps plus self-relative glide transitions, removed the floating artwork circle from the Lyrics screen for an uncluttered layout, and polished the TAP Sync button in the Custom Lyrics Editor",
      "Widget Customizer & Live Settings Preview (v2.0.3): Customize your home screen Lyrics widget offline from Settings > Widgets or widget long-press with live 2:1 preview, Same/Different Photo Picker + Album Art & Swap, 9 Frame styles (None, Rounded, Circle, Polaroid, Neon, Gradient ring, Film, Stamp, Vinyl) with 6 accent colors, corner radius, border width & in-app Float/Spin/Pulse motion, 5 Backgrounds (Photo, Aurora, Sunset, Ocean, Solid) with Blur (0-60), Darkness (0-100%) & brightness contrast warning, fixed 2:1 Background Cropper (800x400 JPEG), Small/Wide/Large prebuilt Canvas bitmaps, clean title+artist view for songs without lyrics, and Developer Mode JSON export + bitmap rebuild timer",
      "Developer Mode & Offline Custom Lyrics Editor (v2.0.2): Tap Build number 7 times in Settings > About to unlock Developer mode (ម៉ូដអ្នកអភិវឌ្ឍន៍) with a non-destructive hide/show switch (turning off hides developer tools without losing saved custom lyrics or drafts), Add/Edit lyrics buttons in the Lyrics screen, 2-step Write & TAP Sync editor with .lrc/.txt import, Play/Pause/-3s/Prev line/Undo/0.75x-1x speed, [mm:ss.xx] ±0.1s fine adjustment, -5s..+5s per-song global offset, live animation Preview mode, Room offline storage with priority over LRCLIB, .lrc export/share, auto-save drafts, unsaved confirmation, and full EN/KM localization"
    )

    fun parseVersionJson(rawJson: String): RemoteVersionInfo {
      val obj = JSONObject(rawJson.trim())
      val firstElement = obj.optJSONArray("elements")?.optJSONObject(0)
      val rawVersionName = obj.optString("versionName", "")
        .ifBlank { obj.optString("tag_name", "") }
        .ifBlank { obj.optString("version", "") }
        .ifBlank { firstElement?.optString("versionName", "").orEmpty() }
      val versionName = rawVersionName
        .trim()
        .removePrefix("v")
        .removePrefix("V")
      if (versionName.isBlank()) {
        throw IllegalArgumentException("version.json missing versionName")
      }
      val explicitCode = obj.optLong("versionCode", 0L)
        .takeIf { it > 0L }
        ?: obj.optLong("buildNumber", 0L).takeIf { it > 0L }
        ?: firstElement?.optLong("versionCode", 0L)?.takeIf { it > 0L }
        ?: 0L
      val versionCode = if (explicitCode > 0L) {
        explicitCode
      } else {
        GitHubUpdater.deriveVersionCodeFromTag(versionName)
      }
      val releaseDate = obj.optString("releaseDate", "")
        .ifBlank { obj.optString("publishedAt", "").take(10) }
        .trim()
      val apkUrl = obj.optString("apkUrl", "").trim()
      val sha256 = obj.optString("sha256", "").trim().lowercase(Locale.ROOT)
      val releasePageUrl = obj.optString("releasePageUrl", DEFAULT_RELEASE_PAGE_URL)
        .trim()
        .ifBlank { DEFAULT_RELEASE_PAGE_URL }
      val isMandatory = obj.optBoolean("mandatory", false) || obj.optBoolean("critical", false)
      val numericTimestampMs = listOf("releaseTimestampMs", "buildTimestampMs", "timestampMs")
        .firstNotNullOfOrNull { key -> obj.optLong(key, 0L).takeIf { it > 0L } }
        ?: 0L
      val releaseTimestampMs = if (numericTimestampMs > 0L) {
        numericTimestampMs
      } else {
        listOf("releaseTimestamp", "publishedAt", "updatedAt", "createdAt")
          .firstNotNullOfOrNull { key ->
            GitHubUpdater.parseIsoTimestampMs(obj.optString(key, "")).takeIf { it > 0L }
          } ?: 0L
      }

      val notes = mutableListOf<String>()
      val notesArr = obj.optJSONArray("notes")
      if (notesArr != null) {
        for (i in 0 until notesArr.length()) {
          val item = notesArr.optString(i, "").trim()
          if (item.isNotBlank()) notes.add(item)
        }
      } else {
        val bodyStr = obj.optString("body", "").trim()
        if (bodyStr.isNotBlank()) {
          bodyStr.lines()
            .map { it.trim().removePrefix("- ").removePrefix("* ").removePrefix("• ").trim() }
            .filter { it.isNotBlank() }
            .forEach { notes.add(it) }
        }
      }

      return RemoteVersionInfo(
        versionName = versionName,
        versionCode = versionCode,
        releaseDate = releaseDate,
        apkUrl = apkUrl,
        sha256 = sha256,
        notes = notes,
        releasePageUrl = releasePageUrl,
        isMandatory = isMandatory,
        releaseTimestampMs = releaseTimestampMs
      )
    }

    fun isReleaseNewerThanInstalled(
      installed: InstalledAppInfo,
      remote: RemoteVersionInfo
    ): Boolean {
      return compareVersions(
        installedVersionCode = installed.versionCode,
        remote = remote,
        installedBuildTimestampMs = installed.buildTimestampMs
      ) is VersionComparisonOutcome.UpdateAvailable
    }

    fun compareVersions(
      installedVersionCode: Long,
      remote: RemoteVersionInfo,
      installedBuildTimestampMs: Long = 0L
    ): VersionComparisonOutcome {
      return when {
        remote.versionCode > installedVersionCode || GitHubUpdater.isSameVersionLaterTimestamp(
          installedBuildTimestampMs = installedBuildTimestampMs,
          installedVersionCode = installedVersionCode,
          remoteVersionCode = remote.versionCode,
          remoteReleaseTimestampMs = remote.releaseTimestampMs
        ) -> VersionComparisonOutcome.UpdateAvailable(remote)
        remote.versionCode == installedVersionCode -> VersionComparisonOutcome.UpToDate(remote)
        else -> VersionComparisonOutcome.NewerInstalled(remote)
      }
    }

    fun computeSha256Hex(file: File): String {
      val digest = MessageDigest.getInstance("SHA-256")
      FileInputStream(file).use { input ->
        val buffer = ByteArray(32 * 1024)
        while (true) {
          val read = input.read(buffer)
          if (read == -1) break
          digest.update(buffer, 0, read)
        }
      }
      return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun hasEnoughStorageBytes(availableBytes: Long, remainingDownloadBytes: Long): Boolean {
      val needed = if (remainingDownloadBytes > 0L) {
        remainingDownloadBytes + MIN_EXTRA_STORAGE_BYTES
      } else {
        FALLBACK_REQUIRED_BYTES
      }
      return availableBytes >= needed
    }

    fun formatSpeed(bytesPerSec: Long): String {
      if (bytesPerSec <= 0L) return "0 KB/s"
      val kb = bytesPerSec / 1024.0
      return if (kb >= 1024.0) {
        String.format(Locale.US, "%.1f MB/s", kb / 1024.0)
      } else {
        String.format(Locale.US, "%.0f KB/s", kb)
      }
    }

    fun formatBytesMb(bytes: Long): String {
      if (bytes <= 0L) return "0.0 MB"
      return String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun parseContentRangeTotal(header: String?): Long? {
      if (header.isNullOrBlank()) return null
      val slashIdx = header.lastIndexOf('/')
      if (slashIdx == -1 || slashIdx >= header.lastIndex) return null
      val totalStr = header.substring(slashIdx + 1).trim()
      if (totalStr == "*") return null
      return totalStr.toLongOrNull()
    }

    private val sharedApiClient = OkHttpClient.Builder()
      .connectTimeout(15, TimeUnit.SECONDS)
      .readTimeout(25, TimeUnit.SECONDS)
      .followRedirects(true)
      .build()

    fun deriveReleaseAssetVersionJsonUrl(apkUrl: String): String? {
      val trimmed = apkUrl.trim()
      if (trimmed.isBlank()) return null
      val parsed = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return null
      val host = parsed.host?.lowercase(Locale.ROOT).orEmpty()
      if (host != "github.com" && !host.endsWith(".github.com")) return null
      val pathSegments = parsed.path
        ?.trim('/')
        ?.split('/')
        ?.filter { it.isNotEmpty() }
        .orEmpty()
      val dlIndex = pathSegments.indexOf("download")
      if (dlIndex < 3 || pathSegments.getOrNull(dlIndex - 1) != "releases" || dlIndex + 2 >= pathSegments.size) {
        return null
      }
      val owner = pathSegments[0]
      val repo = pathSegments[1]
      val tag = pathSegments[dlIndex + 1]
      if (owner.isBlank() || repo.isBlank() || tag.isBlank()) return null
      return "https://github.com/$owner/$repo/releases/download/$tag/version.json"
    }

    private data class AuthoritativeReleaseMetadata(
      val sha256: String?,
      val releaseTimestampMs: Long,
      val fullInfo: RemoteVersionInfo? = null
    )

    private fun fetchAuthoritativeReleaseMetadata(apkUrl: String): AuthoritativeReleaseMetadata? {
      val releaseVersionJsonUrl = deriveReleaseAssetVersionJsonUrl(apkUrl) ?: return null
      // 1. Prefer version.json attached directly to this GitHub Release tag
      runCatching {
        val req = Request.Builder()
          .url(releaseVersionJsonUrl)
          .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
          .header("User-Agent", "AURIX-Android-Updater")
          .header("Cache-Control", "no-cache")
          .build()
        sharedApiClient.newCall(req).execute().use { resp ->
          if (resp.isSuccessful) {
            val body = resp.body?.string().orEmpty()
            if (body.isNotBlank()) {
              val parsed = parseVersionJson(body)
              val candidate = parsed.sha256.trim().lowercase(Locale.ROOT)
              val validSha = candidate.takeIf { SHA256_HEX_REGEX.matches(it) }
              return AuthoritativeReleaseMetadata(
                sha256 = validSha,
                releaseTimestampMs = parsed.releaseTimestampMs,
                fullInfo = parsed
              )
            }
          }
        }
      }
      // 2. Fallback to sibling <apkUrl>.sha256 release asset
      runCatching {
        val shaUrl = "${apkUrl.trim()}.sha256"
        val req = Request.Builder()
          .url(shaUrl)
          .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
          .header("User-Agent", "AURIX-Android-Updater")
          .header("Cache-Control", "no-cache")
          .build()
        sharedApiClient.newCall(req).execute().use { resp ->
          if (resp.isSuccessful) {
            val token = resp.body?.string().orEmpty()
              .trim()
              .split(Regex("\\s+"))
              .firstOrNull()
              ?.lowercase(Locale.ROOT)
              .orEmpty()
            if (SHA256_HEX_REGEX.matches(token)) {
              return AuthoritativeReleaseMetadata(sha256 = token, releaseTimestampMs = 0L)
            }
          }
        }
      }
      return null
    }

    private fun fetchAuthoritativeReleaseSha256(apkUrl: String): String? {
      return fetchAuthoritativeReleaseMetadata(apkUrl)?.sha256
    }

    suspend fun fetchLatestReleaseDirect(
      context: Context,
      installed: InstalledAppInfo,
      owner: String,
      repo: String,
      versionJsonUrl: String = VERSION_JSON_URL
    ): Result<RemoteVersionInfo> = withContext(Dispatchers.IO) {
      val cleanOwner = owner.trim().ifBlank { "MEYYYNASH" }
      val cleanRepo = repo.trim().ifBlank { "AURIX" }
      val isDefaultManifest = versionJsonUrl == VERSION_JSON_URL
      val baseUrl = if (isDefaultManifest) {
        "https://raw.githubusercontent.com/$cleanOwner/$cleanRepo/main/version.json"
      } else {
        versionJsonUrl
      }
      val requestUrl = if (baseUrl.startsWith("https://raw.githubusercontent.com/", ignoreCase = true)) {
        val separator = if ('?' in baseUrl) "&" else "?"
        "${baseUrl}${separator}_cb=${System.currentTimeMillis() / 15_000L}"
      } else {
        baseUrl
      }

      try {
        val req = Request.Builder()
          .url(requestUrl)
          .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
          .header("User-Agent", "AURIX-Android-Updater")
          .header("Cache-Control", "no-cache")
          .build()

        sharedApiClient.newCall(req).execute().use { response ->
          if (response.isSuccessful) {
            val body = response.body?.string().orEmpty()
            if (body.isNotBlank()) {
              val parsed = parseVersionJson(body)
              val resolved = if (isDefaultManifest) {
                val releaseMeta = fetchAuthoritativeReleaseMetadata(parsed.apkUrl)
                val fullRelease = releaseMeta?.fullInfo
                if (releaseMeta != null) {
                  val base = if (
                    fullRelease != null && (
                      fullRelease.versionCode > parsed.versionCode ||
                        (fullRelease.versionCode == parsed.versionCode &&
                          fullRelease.releaseTimestampMs >= parsed.releaseTimestampMs)
                      )
                  ) {
                    fullRelease
                  } else {
                    parsed
                  }
                  val mergedSha = releaseMeta.sha256?.takeIf {
                    !it.equals(base.sha256, ignoreCase = true)
                  } ?: base.sha256
                  val mergedTs = maxOf(parsed.releaseTimestampMs, releaseMeta.releaseTimestampMs)
                  if (mergedSha != base.sha256 || mergedTs != base.releaseTimestampMs) {
                    base.copy(sha256 = mergedSha, releaseTimestampMs = mergedTs)
                  } else {
                    base
                  }
                } else {
                  parsed
                }
              } else {
                parsed
              }
              return@withContext Result.success(resolved)
            }
          }
          if (response.code == 404 || response.code == 429 || response.code in 500..599) {
            return@withContext fallbackToGitHubReleasesDirect(context, cleanOwner, cleanRepo)
          }
          Result.failure(IOException("Update server returned HTTP ${response.code}"))
        }
      } catch (e: Exception) {
        if (e is UnknownHostException || e is SocketTimeoutException || e is ConnectException || e is SSLHandshakeException) {
          Result.failure(e)
        } else {
          fallbackToGitHubReleasesDirect(context, cleanOwner, cleanRepo)
        }
      }
    }

    private suspend fun fallbackToGitHubReleasesDirect(
      context: Context,
      owner: String,
      repo: String
    ): Result<RemoteVersionInfo> {
      return when (val gh = GitHubUpdater.checkForUpdates(context, owner, repo)) {
        is UpdateCheckStatus.UpdateAvailable -> Result.success(gh.release.toRemoteVersionInfoDirect(owner, repo))
        is UpdateCheckStatus.UpToDate -> Result.success(gh.release.toRemoteVersionInfoDirect(owner, repo))
        is UpdateCheckStatus.DowngradeBlocked -> Result.success(gh.release.toRemoteVersionInfoDirect(owner, repo))
        is UpdateCheckStatus.Error -> Result.failure(IOException(gh.message))
        else -> Result.failure(IOException("Unable to fetch release metadata"))
      }
    }

    private fun GitHubRelease.toRemoteVersionInfoDirect(owner: String, repo: String): RemoteVersionInfo {
      val assetMeta = fetchAuthoritativeReleaseMetadata(apkUrl)
      val assetInfo = assetMeta?.fullInfo
      val parsedNotes = body.lines()
        .map { it.trim().removePrefix("- ").removePrefix("* ").removePrefix("• ").trim() }
        .filter {
          it.isNotBlank() &&
            !it.startsWith("versionCode:", ignoreCase = true) &&
            !it.startsWith("releaseTimestampMs:", ignoreCase = true) &&
            !it.startsWith("buildTimestampMs:", ignoreCase = true) &&
            !it.startsWith("mandatory:", ignoreCase = true)
        }
      val resolvedCode = maxOf(
        if (versionCode > 0L) versionCode else GitHubUpdater.deriveVersionCodeFromTag(tagName),
        assetInfo?.versionCode ?: 0L
      )
      val resolvedTimestampMs = maxOf(releaseTimestampMs, assetMeta?.releaseTimestampMs ?: 0L)
      return RemoteVersionInfo(
        versionName = assetInfo?.versionName?.takeIf { it.isNotBlank() }
          ?: tagName.removePrefix("v").removePrefix("V"),
        versionCode = resolvedCode,
        releaseDate = assetInfo?.releaseDate?.ifBlank { releaseDate }?.ifBlank { APP_RELEASE_DATE }
          ?: releaseDate.ifBlank { APP_RELEASE_DATE },
        apkUrl = apkUrl,
        sha256 = assetMeta?.sha256.orEmpty(),
        notes = assetInfo?.notes?.takeIf { it.isNotEmpty() } ?: parsedNotes,
        releasePageUrl = "https://github.com/$owner/$repo/releases/tag/$tagName",
        isMandatory = isMandatory || (assetInfo?.isMandatory == true),
        releaseTimestampMs = resolvedTimestampMs
      )
    }
  }

  private val downloadClient = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS)
    .readTimeout(90, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

  private val _uiState = MutableStateFlow(
    UpdateUiState(installed = GitHubUpdater.getInstalledAppInfo(context))
  )
  val uiState: StateFlow<UpdateUiState> = _uiState.asStateFlow()

  private var checkJob: Job? = null
  private var downloadJob: Job? = null

  @Volatile
  private var activeCall: Call? = null

  @Volatile
  private var pauseRequested: Boolean = false

  @Volatile
  private var cancelRequested: Boolean = false

  @Volatile
  private var awaitingPermissionReturn: Boolean = false

  @Volatile
  private var awaitingInstallReturn: Boolean = false

  @Volatile
  private var pendingTargetVersionCode: Long = 0L

  init {
    scope.launch(Dispatchers.IO) {
      runCatching { restoreInterruptedOrValidatedState() }
    }
  }

  private fun getUpdateDir(): File {
    val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  private fun getFinalApkFile(): File = File(getUpdateDir(), APK_FILE_NAME)
  private fun getPartApkFile(): File = File(getUpdateDir(), PART_FILE_NAME)
  private fun getMetaFile(): File = File(getUpdateDir(), META_FILE_NAME)

  private fun saveDownloadMeta(release: RemoteVersionInfo, totalBytes: Long, downloadedBytes: Long) {
    try {
      val json = JSONObject().apply {
        put("versionName", release.versionName)
        put("versionCode", release.versionCode)
        put("releaseDate", release.releaseDate)
        put("releaseTimestampMs", release.releaseTimestampMs)
        put("apkUrl", release.apkUrl)
        put("sha256", release.sha256)
        put("releasePageUrl", release.releasePageUrl)
        put("isMandatory", release.isMandatory)
        put("totalBytes", totalBytes)
        put("downloadedBytes", downloadedBytes)
        put("notes", JSONArray(release.notes))
      }
      getMetaFile().writeText(json.toString())
    } catch (_: Exception) {
      // Best-effort sidecar persistence
    }
  }

  private data class PersistedDownloadMeta(
    val release: RemoteVersionInfo,
    val totalBytes: Long
  )

  private fun loadDownloadMeta(): PersistedDownloadMeta? {
    return try {
      val file = getMetaFile()
      if (!file.exists()) return null
      val raw = file.readText()
      if (raw.isBlank()) return null
      val release = parseVersionJson(raw)
      val totalBytes = JSONObject(raw).optLong("totalBytes", 0L)
      PersistedDownloadMeta(release = release, totalBytes = totalBytes)
    } catch (_: Exception) {
      null
    }
  }

  private fun clearPartialFiles(keepFinalApk: Boolean = false) {
    try {
      getPartApkFile().takeIf { it.exists() }?.delete()
      getMetaFile().takeIf { it.exists() }?.delete()
      if (!keepFinalApk) {
        getFinalApkFile().takeIf { it.exists() }?.delete()
      }
    } catch (_: Exception) {
    }
  }

  private fun restoreInterruptedOrValidatedState() {
    val installed = GitHubUpdater.getInstalledAppInfo(context)
    val persisted = loadDownloadMeta()
    val persistedIsNewerSameVersion = persisted != null &&
      GitHubUpdater.isSameVersionLaterTimestamp(
        installedBuildTimestampMs = installed.buildTimestampMs,
        installedVersionCode = installed.versionCode,
        remoteVersionCode = persisted.release.versionCode,
        remoteReleaseTimestampMs = persisted.release.releaseTimestampMs
      )
    GitHubUpdater.cleanupObsoleteApks(
      context,
      installed.versionCode,
      keepSameVersionCode = persistedIsNewerSameVersion
    )

    val validated = GitHubUpdater.hasValidatedNewerApk(
      context,
      allowSameVersionCode = persistedIsNewerSameVersion
    )
    val partFile = getPartApkFile()

    if (persisted != null && !isReleaseNewerThanInstalled(installed, persisted.release)) {
      clearPartialFiles(keepFinalApk = false)
    } else if (validated != null && (persisted == null || validated.apkVersionCode >= persisted.release.versionCode)) {
      val release = persisted?.release ?: RemoteVersionInfo(
        versionName = validated.tagName.removePrefix("v"),
        versionCode = validated.apkVersionCode,
        releaseDate = "",
        apkUrl = "",
        sha256 = "",
        notes = emptyList(),
        releasePageUrl = DEFAULT_RELEASE_PAGE_URL
      )
      _uiState.update {
        it.copy(
          stage = UpdateStage.Available,
          installed = installed,
          latestRelease = release,
          subtitleMessage = "Update ${release.tagName} verified & ready to install",
          statusMessage = "Update ready (${release.tagName})",
          progress = 1f,
          isValidatedReady = true,
          validatedApkPath = validated.filePath,
          canResumePartial = false,
          isPaused = false
        )
      }
      return
    } else if (persisted != null && partFile.exists() && partFile.length() > 0L) {
      val partBytes = partFile.length()
      val totalBytes = persisted.totalBytes
      val frac = if (totalBytes > 0L) (partBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f) else 0f
      val pct = (frac * 100).toInt()
      _uiState.update {
        it.copy(
          stage = UpdateStage.Available,
          installed = installed,
          latestRelease = persisted.release,
          subtitleMessage = "Paused at $pct% (${formatBytesMb(partBytes)}) — tap Resume Download",
          statusMessage = "Download paused at $pct%",
          progress = frac,
          downloadedBytes = partBytes,
          totalBytes = totalBytes,
          isPaused = true,
          canResumePartial = true
        )
      }
      return
    }

    _uiState.update {
      it.copy(installed = installed)
    }
  }

  @Suppress("DEPRECATION")
  private fun isNetworkAvailable(): Boolean {
    return runCatching {
      val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
      val network = cm.activeNetwork
      if (network != null) {
        val caps = cm.getNetworkCapabilities(network)
        if (caps != null) {
          return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
      }
      cm.activeNetworkInfo?.isConnected == true
    }.getOrDefault(true)
  }

  fun checkForUpdates(
    githubOwner: String = "MEYYYNASH",
    githubRepo: String = "AURIX",
    silent: Boolean = false
  ) {
    val cur = _uiState.value
    if (cur.stage == UpdateStage.Checking || (cur.stage == UpdateStage.Downloading && !cur.isPaused)) return

    checkJob?.cancel()
    checkJob = scope.launch {
      val installed = withContext(Dispatchers.IO) { GitHubUpdater.getInstalledAppInfo(context) }

      if (!silent || cur.stage == UpdateStage.Idle || cur.stage == UpdateStage.Error) {
        _uiState.update {
          it.copy(
            stage = UpdateStage.Checking,
            installed = installed,
            subtitleMessage = "Contacting release server…",
            statusMessage = "Checking for updates…",
            errorMessage = null,
            lastFailedOperation = FailedOperation.None
          )
        }
      }

      if (!isNetworkAvailable()) {
        if (!silent) {
          _uiState.update {
            it.copy(
              stage = UpdateStage.Error,
              subtitleMessage = "No internet connection — connect and retry",
              statusMessage = "Offline — unable to check updates",
              errorMessage = "You appear to be offline. Check your Wi-Fi or mobile data and tap Retry.",
              lastFailedOperation = FailedOperation.Check
            )
          }
        } else {
          _uiState.update { it.copy(stage = UpdateStage.Idle, installed = installed) }
        }
        return@launch
      }

      val outcome = withContext(Dispatchers.IO) {
        fetchRemoteRelease(installed, githubOwner, githubRepo)
      }

      outcome.onSuccess { remote ->
        when (val cmp = compareVersions(installed.versionCode, remote, installed.buildTimestampMs)) {
          is VersionComparisonOutcome.UpdateAvailable -> {
            val partFile = getPartApkFile()
            val meta = loadDownloadMeta()
            val hasResumablePart = meta != null &&
              meta.release.versionCode == remote.versionCode &&
              meta.release.releaseTimestampMs == remote.releaseTimestampMs &&
              meta.release.apkUrl == remote.apkUrl &&
              (meta.release.sha256.isBlank() || remote.sha256.isBlank() ||
                meta.release.sha256.equals(remote.sha256, ignoreCase = true)) &&
              partFile.exists() &&
              partFile.length() > 0L

            val allowSameValidated = GitHubUpdater.isSameVersionLaterTimestamp(
              installedBuildTimestampMs = installed.buildTimestampMs,
              installedVersionCode = installed.versionCode,
              remoteVersionCode = remote.versionCode,
              remoteReleaseTimestampMs = remote.releaseTimestampMs
            )
            val validated = GitHubUpdater.hasValidatedNewerApk(
              context,
              allowSameVersionCode = allowSameValidated
            )
            val isSameValidated = validated != null &&
              validated.apkVersionCode == remote.versionCode &&
              (meta == null || meta.release.releaseTimestampMs == remote.releaseTimestampMs) &&
              (remote.sha256.isBlank() || runCatching {
                computeSha256Hex(File(validated.filePath)).equals(remote.sha256, ignoreCase = true)
              }.getOrDefault(false))

            if (!hasResumablePart && meta != null && (meta.release.versionCode != remote.versionCode || meta.release.releaseTimestampMs != remote.releaseTimestampMs)) {
              clearPartialFiles(keepFinalApk = false)
            }

            val partLen = if (hasResumablePart) partFile.length() else 0L
            val totalLen = if (hasResumablePart) (meta?.totalBytes ?: 0L) else 0L
            val partFrac = if (hasResumablePart && totalLen > 0L) {
              (partLen.toFloat() / totalLen.toFloat()).coerceIn(0f, 0.99f)
            } else if (isSameValidated) 1f else 0f

            _uiState.update {
              it.copy(
                stage = UpdateStage.Available,
                installed = installed,
                latestRelease = remote,
                subtitleMessage = when {
                  isSameValidated -> "AURIX ${remote.tagName} is verified and ready to install"
                  hasResumablePart -> "Download paused at ${(partFrac * 100).toInt()}% — tap Resume Download"
                  else -> "AURIX ${remote.tagName} is ready to download"
                },
                statusMessage = "Update available: ${remote.tagName} (code ${remote.versionCode})",
                progress = partFrac,
                downloadedBytes = partLen,
                totalBytes = totalLen,
                speedBytesPerSec = 0L,
                isPaused = hasResumablePart,
                canResumePartial = hasResumablePart,
                isValidatedReady = isSameValidated,
                validatedApkPath = if (isSameValidated) validated?.filePath else null,
                errorMessage = null,
                lastFailedOperation = FailedOperation.None
              )
            }
            AppNotificationHelper.notifyUpdateAvailableIfNeeded(context, remote, force = false)
          }

          is VersionComparisonOutcome.UpToDate -> {
            clearPartialFiles(keepFinalApk = false)
            _uiState.update {
              it.copy(
                stage = UpdateStage.UpToDate,
                installed = installed,
                latestRelease = remote,
                subtitleMessage = "You're running the latest AURIX release",
                statusMessage = "You are on the latest version (v${installed.versionName})",
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = 0L,
                speedBytesPerSec = 0L,
                isPaused = false,
                canResumePartial = false,
                isValidatedReady = false,
                validatedApkPath = null,
                errorMessage = null,
                lastFailedOperation = FailedOperation.None
              )
            }
          }

          is VersionComparisonOutcome.NewerInstalled -> {
            clearPartialFiles(keepFinalApk = false)
            _uiState.update {
              it.copy(
                stage = UpdateStage.UpToDate,
                installed = installed,
                latestRelease = remote,
                subtitleMessage = "Installed build (code ${installed.versionCode}) is ahead of release",
                statusMessage = "Up to date (v${installed.versionName})",
                progress = 0f,
                isPaused = false,
                canResumePartial = false,
                isValidatedReady = false,
                errorMessage = null,
                lastFailedOperation = FailedOperation.None
              )
            }
          }
        }
      }.onFailure { err ->
        if (silent) {
          _uiState.update {
            it.copy(
              stage = UpdateStage.Idle,
              installed = installed
            )
          }
        } else {
          val msg = mapErrorMessage(err)
          _uiState.update {
            it.copy(
              stage = UpdateStage.Error,
              installed = installed,
              subtitleMessage = "Couldn't check for updates — tap Retry",
              statusMessage = msg,
              errorMessage = msg,
              lastFailedOperation = FailedOperation.Check
            )
          }
        }
      }
    }
  }

  private suspend fun fetchRemoteRelease(
    installed: InstalledAppInfo,
    owner: String,
    repo: String
  ): Result<RemoteVersionInfo> {
    return fetchLatestReleaseDirect(
      context = context,
      installed = installed,
      owner = owner,
      repo = repo,
      versionJsonUrl = versionJsonUrl
    )
  }

  fun startOrResumeDownload() {
    val state = _uiState.value
    if (state.stage == UpdateStage.Downloading && !state.isPaused) return
    val release = state.latestRelease ?: run {
      checkForUpdates()
      return
    }

    if (!isReleaseNewerThanInstalled(state.installed, release)) {
      _uiState.update {
        it.copy(
          stage = UpdateStage.UpToDate,
          subtitleMessage = "You're already on v${state.installed.versionName}",
          statusMessage = "Already up to date"
        )
      }
      return
    }

    if (state.isValidatedReady) {
      launchSystemInstaller()
      return
    }

    if (release.apkUrl.isBlank()) {
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          subtitleMessage = "Release has no downloadable APK URL",
          statusMessage = "Missing APK download link in version.json",
          errorMessage = "No APK URL provided for ${release.tagName}.",
          lastFailedOperation = FailedOperation.Download
        )
      }
      return
    }

    if (!isNetworkAvailable()) {
      val noNetMsg = localizedErrorString(UpdateDownloadErrorKind.NoInternet)
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          subtitleMessage = noNetMsg,
          statusMessage = noNetMsg,
          errorMessage = noNetMsg,
          errorKind = UpdateDownloadErrorKind.NoInternet,
          retryCooldownSeconds = 0,
          errorTimestampMs = System.currentTimeMillis(),
          lastFailedOperation = FailedOperation.Download
        )
      }
      return
    }

    downloadJob?.cancel()
    pauseRequested = false
    cancelRequested = false

    BackgroundDownloadService.startSync(context)
    downloadJob = scope.launch {
      downloadAndVerifyInternal(release)
    }
  }

  private suspend fun downloadAndVerifyInternal(release: RemoteVersionInfo) {
    val finalFile = getFinalApkFile()
    val partFile = getPartApkFile()
    val downloadDir = getUpdateDir()

    val existingMeta = loadDownloadMeta()
    val canAppend = existingMeta != null &&
      existingMeta.release.versionCode == release.versionCode &&
      existingMeta.release.releaseTimestampMs == release.releaseTimestampMs &&
      existingMeta.release.apkUrl == release.apkUrl &&
      (existingMeta.release.sha256.isBlank() || release.sha256.isBlank() ||
        existingMeta.release.sha256.equals(release.sha256, ignoreCase = true)) &&
      partFile.exists() &&
      partFile.length() > 0L

    if (!canAppend) {
      if (partFile.exists()) partFile.delete()
      if (finalFile.exists()) finalFile.delete()
    }

    var downloadedBytes = if (canAppend) partFile.length() else 0L
    var knownTotalBytes = if (canAppend) existingMeta?.totalBytes ?: 0L else 0L
    val initialProgress = if (knownTotalBytes > 0L) {
      (downloadedBytes.toFloat() / knownTotalBytes.toFloat()).coerceIn(0f, 0.99f)
    } else 0f

    _uiState.update {
      it.copy(
        stage = UpdateStage.Downloading,
        subtitleMessage = if (canAppend) "Resuming ${release.tagName} download…" else "Starting ${release.tagName} download…",
        statusMessage = "Connecting to server…",
        progress = initialProgress,
        downloadedBytes = downloadedBytes,
        totalBytes = knownTotalBytes,
        speedBytesPerSec = 0L,
        isPaused = false,
        canResumePartial = canAppend,
        errorMessage = null,
        errorKind = UpdateDownloadErrorKind.None,
        retryCooldownSeconds = 0,
        errorTimestampMs = 0L,
        requiresUnknownAppsPermission = false,
        lastFailedOperation = FailedOperation.None
      )
    }

    try {
      withContext(Dispatchers.IO) {
        val reqBuilder = Request.Builder()
          .url(release.apkUrl)
          .header("User-Agent", "AURIX-Android-Updater")
        if (downloadedBytes > 0L) {
          reqBuilder.header("Range", "bytes=$downloadedBytes-")
        }

        val call = downloadClient.newCall(reqBuilder.build())
        activeCall = call

        call.execute().use { response ->
          if (response.code == 416 && downloadedBytes > 0L) {
            if (knownTotalBytes > 0L && downloadedBytes == knownTotalBytes) {
              return@use
            }
            partFile.delete()
            downloadedBytes = 0L
            knownTotalBytes = 0L
            throw IOException("Partial range expired. Please tap Retry.")
          }

          if (!response.isSuccessful) {
            android.util.Log.w(
              "UpdateManager",
              "Download failed with HTTP ${response.code} for ${release.apkUrl}"
            )
            throw ApkHttpStatusException(response.code, release.apkUrl)
          }

          val body = response.body ?: throw IOException("Empty download body from server")
          val isPartialResponse = response.code == 206 && downloadedBytes > 0L

          val totalFromHeader = if (isPartialResponse) {
            parseContentRangeTotal(response.header("Content-Range"))
              ?: body.contentLength().takeIf { it > 0L }?.let { downloadedBytes + it }
              ?: knownTotalBytes
          } else {
            downloadedBytes = 0L
            if (partFile.exists()) partFile.delete()
            body.contentLength().coerceAtLeast(0L)
          }
          knownTotalBytes = totalFromHeader

          val remainingBytes = if (knownTotalBytes > 0L) {
            (knownTotalBytes - downloadedBytes).coerceAtLeast(0L)
          } else {
            -1L
          }

          val availableBytes = StatFs(downloadDir.absolutePath).availableBytes
          if (!hasEnoughStorageBytes(availableBytes, remainingBytes)) {
            val needMb = if (remainingBytes > 0L) {
              (remainingBytes + MIN_EXTRA_STORAGE_BYTES) / (1024L * 1024L)
            } else {
              FALLBACK_REQUIRED_BYTES / (1024L * 1024L)
            }
            throw LowStorageException(
              "Low storage: need at least ${needMb} MB free to download AURIX ${release.tagName}."
            )
          }

          saveDownloadMeta(release, knownTotalBytes, downloadedBytes)

          body.byteStream().use { input ->
            FileOutputStream(partFile, isPartialResponse).use { output ->
              val buffer = ByteArray(16 * 1024)
              var lastEmitTime = System.currentTimeMillis()
              var bytesSinceLastSample = 0L
              var smoothedSpeed = 0L

              while (coroutineContext.isActive && !pauseRequested && !cancelRequested) {
                val read = input.read(buffer)
                if (read == -1) break
                output.write(buffer, 0, read)
                downloadedBytes += read
                bytesSinceLastSample += read

                val now = System.currentTimeMillis()
                val elapsedMs = now - lastEmitTime
                if (elapsedMs >= 250L) {
                  val instantSpeed = (bytesSinceLastSample * 1000L) / elapsedMs.coerceAtLeast(1L)
                  smoothedSpeed = if (smoothedSpeed == 0L) {
                    instantSpeed
                  } else {
                    ((smoothedSpeed * 6L) + (instantSpeed * 4L)) / 10L
                  }
                  lastEmitTime = now
                  bytesSinceLastSample = 0L

                  val progress = if (knownTotalBytes > 0L) {
                    (downloadedBytes.toFloat() / knownTotalBytes.toFloat()).coerceIn(0f, 1f)
                  } else -1f
                  val pctText = if (progress >= 0f) "${(progress * 100).toInt()}%" else formatBytesMb(downloadedBytes)
                  val speedLabel = formatSpeed(smoothedSpeed)

                  saveDownloadMeta(release, knownTotalBytes, downloadedBytes)
                  _uiState.update {
                    it.copy(
                      stage = UpdateStage.Downloading,
                      subtitleMessage = "Downloading ${release.tagName} · $speedLabel",
                      statusMessage = "Downloading $pctText ($speedLabel)",
                      progress = progress,
                      downloadedBytes = downloadedBytes,
                      totalBytes = knownTotalBytes,
                      speedBytesPerSec = smoothedSpeed,
                      isPaused = false,
                      canResumePartial = true
                    )
                  }
                }
              }
              output.flush()
            }
          }
        }
      }

      activeCall = null

      if (cancelRequested) {
        clearPartialFiles(keepFinalApk = false)
        _uiState.update {
          it.copy(
            stage = if (it.latestRelease != null && isReleaseNewerThanInstalled(it.installed, it.latestRelease)) {
              UpdateStage.Available
            } else {
              UpdateStage.Idle
            },
            subtitleMessage = "Download canceled",
            statusMessage = if (it.latestRelease != null) {
              "Update available: ${it.latestRelease.tagName}"
            } else {
              "Ready to check for updates"
            },
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = 0L,
            speedBytesPerSec = 0L,
            isPaused = false,
            canResumePartial = false
          )
        }
        return
      }

      if (pauseRequested) {
        val pct = if (knownTotalBytes > 0L) {
          ((downloadedBytes.toFloat() / knownTotalBytes.toFloat()) * 100).toInt().coerceIn(0, 99)
        } else 0
        _uiState.update {
          it.copy(
            stage = UpdateStage.Available,
            subtitleMessage = "Download paused at $pct% — tap Resume Download",
            statusMessage = "Paused at $pct% (${formatBytesMb(downloadedBytes)})",
            progress = if (knownTotalBytes > 0L) (downloadedBytes.toFloat() / knownTotalBytes.toFloat()).coerceIn(0f, 0.99f) else it.progress,
            downloadedBytes = downloadedBytes,
            totalBytes = knownTotalBytes,
            speedBytesPerSec = 0L,
            isPaused = true,
            canResumePartial = true
          )
        }
        return
      }

      if (knownTotalBytes > 0L && partFile.length() != knownTotalBytes) {
        saveDownloadMeta(release, knownTotalBytes, partFile.length())
        _uiState.update {
          it.copy(
            stage = UpdateStage.Error,
            subtitleMessage = "Connection interrupted — tap Retry to resume",
            statusMessage = "Incomplete transfer (${formatBytesMb(partFile.length())} / ${formatBytesMb(knownTotalBytes)})",
            downloadedBytes = partFile.length(),
            totalBytes = knownTotalBytes,
            speedBytesPerSec = 0L,
            canResumePartial = partFile.length() > 0L,
            errorMessage = "Download interrupted before completion. Tap Retry to resume.",
            lastFailedOperation = FailedOperation.Download
          )
        }
        return
      }

      if (!partFile.renameTo(finalFile)) {
        partFile.copyTo(finalFile, overwrite = true)
        partFile.delete()
      }

      _uiState.update {
        it.copy(
          stage = UpdateStage.Verifying,
          subtitleMessage = "Verifying SHA-256 checksum & APK signature…",
          statusMessage = "Verifying package integrity…",
          progress = 1f,
          speedBytesPerSec = 0L,
          canResumePartial = false,
          isPaused = false
        )
      }

      val verifyError = withContext(Dispatchers.IO) {
        val expectedSha = release.sha256.trim().lowercase(Locale.ROOT)
        if (expectedSha.isNotBlank()) {
          val actualSha = computeSha256Hex(finalFile)
          if (!actualSha.equals(expectedSha, ignoreCase = true)) {
            val authoritativeSha = fetchAuthoritativeReleaseSha256(release.apkUrl)
            if (authoritativeSha == null || !actualSha.equals(authoritativeSha, ignoreCase = true)) {
              clearPartialFiles(keepFinalApk = false)
              return@withContext "SHA-256 verification failed. The corrupted file was deleted."
            }
          }
        }
        val installedSnapshot = _uiState.value.installed
        val allowSameVersion = GitHubUpdater.isSameVersionLaterTimestamp(
          installedBuildTimestampMs = installedSnapshot.buildTimestampMs,
          installedVersionCode = installedSnapshot.versionCode,
          remoteVersionCode = release.versionCode,
          remoteReleaseTimestampMs = release.releaseTimestampMs
        )
        when (val archiveCheck = GitHubUpdater.validateApkArchive(context, finalFile, allowSameVersionCode = allowSameVersion)) {
          is ApkValidationResult.Invalid -> {
            clearPartialFiles(keepFinalApk = false)
            archiveCheck.reason
          }
          is ApkValidationResult.Valid -> null
        }
      }

      if (verifyError != null) {
        _uiState.update {
          it.copy(
            stage = UpdateStage.Error,
            subtitleMessage = "Verification failed — file deleted",
            statusMessage = verifyError,
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = 0L,
            isValidatedReady = false,
            validatedApkPath = null,
            canResumePartial = false,
            errorMessage = verifyError,
            errorKind = UpdateDownloadErrorKind.Custom,
            retryCooldownSeconds = 0,
            errorTimestampMs = System.currentTimeMillis(),
            lastFailedOperation = FailedOperation.Download
          )
        }
        return
      }

      saveDownloadMeta(release, finalFile.length(), finalFile.length())
      _uiState.update {
        it.copy(
          stage = UpdateStage.Available,
          isValidatedReady = true,
          validatedApkPath = finalFile.absolutePath,
          progress = 1f,
          subtitleMessage = "Verified! Ready to install ${release.tagName}",
          statusMessage = "Verified ${release.tagName}",
          errorMessage = null,
          errorKind = UpdateDownloadErrorKind.None,
          retryCooldownSeconds = 0,
          errorTimestampMs = 0L
        )
      }
      AppNotificationHelper.notifyUpdateReadyToInstall(context, release)
      if (isAppInForeground()) {
        launchSystemInstaller()
      }
    } catch (ce: CancellationException) {
      activeCall = null
      if (!pauseRequested && !cancelRequested) throw ce
    } catch (e: LowStorageException) {
      activeCall = null
      val msg = e.message ?: "Low storage space"
      AppNotificationHelper.notifyUpdateDownloadFailed(context, release, msg)
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          subtitleMessage = "Not enough free storage space",
          statusMessage = msg,
          speedBytesPerSec = 0L,
          errorMessage = e.message,
          errorKind = UpdateDownloadErrorKind.Custom,
          retryCooldownSeconds = 0,
          errorTimestampMs = System.currentTimeMillis(),
          lastFailedOperation = FailedOperation.Download
        )
      }
    } catch (e: Exception) {
      activeCall = null
      if (pauseRequested || cancelRequested) return
      val hasPartial = partFile.exists() && partFile.length() > 0L
      val kind = classifyDownloadError(e)
      val msg = localizedErrorString(kind)
      val cooldownSec = if (kind == UpdateDownloadErrorKind.Http404ReleaseBuilding) 30 else 0
      AppNotificationHelper.notifyUpdateDownloadFailed(context, release, msg)
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          subtitleMessage = msg,
          statusMessage = msg,
          downloadedBytes = if (hasPartial) partFile.length() else 0L,
          speedBytesPerSec = 0L,
          canResumePartial = hasPartial,
          errorMessage = msg,
          errorKind = kind,
          retryCooldownSeconds = cooldownSec,
          errorTimestampMs = System.currentTimeMillis(),
          lastFailedOperation = FailedOperation.Download
        )
      }
    }
  }

  fun pauseDownload() {
    if (_uiState.value.stage != UpdateStage.Downloading) return
    pauseRequested = true
    activeCall?.cancel()
  }

  fun cancelDownload() {
    cancelRequested = true
    pauseRequested = false
    activeCall?.cancel()
    downloadJob?.cancel()
    clearPartialFiles(keepFinalApk = false)
    _uiState.update { current ->
      val readyRelease = current.latestRelease?.takeIf {
        isReleaseNewerThanInstalled(current.installed, it)
      }
      current.copy(
        stage = if (readyRelease != null) UpdateStage.Available else UpdateStage.Idle,
        subtitleMessage = if (readyRelease != null) {
          "AURIX ${readyRelease.tagName} is ready to download"
        } else {
          "Over-the-air updates & release notes"
        },
        statusMessage = if (readyRelease != null) {
          "Update available: ${readyRelease.tagName}"
        } else {
          "Download canceled"
        },
        progress = 0f,
        downloadedBytes = 0L,
        totalBytes = 0L,
        speedBytesPerSec = 0L,
        isPaused = false,
        canResumePartial = false,
        isValidatedReady = false,
        validatedApkPath = null,
        errorMessage = null
      )
    }
  }

  fun retryFailedAction() {
    val state = _uiState.value
    when {
      state.lastFailedOperation == FailedOperation.Check -> checkForUpdates()
      state.lastFailedOperation == FailedOperation.Install && state.isValidatedReady -> launchSystemInstaller()
      state.latestRelease != null && isReleaseNewerThanInstalled(state.installed, state.latestRelease) -> startOrResumeDownload()
      else -> checkForUpdates()
    }
  }

  fun launchSystemInstaller() {
    val file = getFinalApkFile()
    val currentState = _uiState.value
    val allowSameVersion = currentState.latestRelease?.let {
      GitHubUpdater.isSameVersionLaterTimestamp(
        installedBuildTimestampMs = currentState.installed.buildTimestampMs,
        installedVersionCode = currentState.installed.versionCode,
        remoteVersionCode = it.versionCode,
        remoteReleaseTimestampMs = it.releaseTimestampMs
      )
    } == true
    when (val archiveCheck = GitHubUpdater.validateApkArchive(context, file, allowSameVersionCode = allowSameVersion)) {
      is ApkValidationResult.Invalid -> {
        clearPartialFiles(keepFinalApk = false)
        _uiState.update {
          it.copy(
            stage = UpdateStage.Error,
            subtitleMessage = "Package check failed — tap Retry",
            statusMessage = archiveCheck.reason,
            isValidatedReady = false,
            validatedApkPath = null,
            errorMessage = archiveCheck.reason,
            lastFailedOperation = FailedOperation.Download
          )
        }
        return
      }
      is ApkValidationResult.Valid -> {
        pendingTargetVersionCode = archiveCheck.versionCode
      }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
      awaitingPermissionReturn = true
      _uiState.update {
        it.copy(
          stage = UpdateStage.Available,
          requiresUnknownAppsPermission = true,
          subtitleMessage = "Allow \"Install unknown apps\" for AURIX in Settings",
          statusMessage = "Permission required: Install unknown apps",
          errorMessage = null
        )
      }
      openUnknownSourcesSettings()
      return
    }

    try {
      awaitingPermissionReturn = false
      awaitingInstallReturn = true
      val latestRel = _uiState.value.latestRelease
      val targetCode = if (pendingTargetVersionCode > 0L) pendingTargetVersionCode else (latestRel?.versionCode ?: 0L)
      val targetReleaseTs = maxOf(latestRel?.releaseTimestampMs ?: 0L, System.currentTimeMillis())
      if (targetCode > 0L) {
        GitHubUpdater.recordInstalledReleaseTimestamp(context, targetCode, targetReleaseTs)
      }
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      _uiState.update {
        it.copy(
          stage = UpdateStage.Installing,
          requiresUnknownAppsPermission = false,
          subtitleMessage = "Confirm update in Android package installer…",
          statusMessage = "Installing AURIX ${it.latestRelease?.tagName ?: ""}…",
          progress = 1f,
          errorMessage = null
        )
      }
      context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
      awaitingInstallReturn = false
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          subtitleMessage = "No package installer found on device",
          statusMessage = "Unable to open Android installer",
          errorMessage = "No system package installer available on this device.",
          lastFailedOperation = FailedOperation.Install
        )
      }
    } catch (_: SecurityException) {
      awaitingInstallReturn = false
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          subtitleMessage = "Installer blocked by device policy",
          statusMessage = "Install blocked by security policy",
          errorMessage = "Install blocked by system security policy.",
          lastFailedOperation = FailedOperation.Install
        )
      }
    } catch (e: Exception) {
      awaitingInstallReturn = false
      val msg = e.localizedMessage ?: "Failed to launch installer"
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          subtitleMessage = "Couldn't open installer — tap Retry",
          statusMessage = msg,
          errorMessage = msg,
          lastFailedOperation = FailedOperation.Install
        )
      }
    }
  }

  fun openUnknownSourcesSettings() {
    try {
      val permIntent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}")
      ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(permIntent)
    } catch (_: Exception) {
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          subtitleMessage = "Open Android Settings -> Install unknown apps",
          statusMessage = "Unable to open permission settings",
          errorMessage = "Please allow 'Install unknown apps' for AURIX in Android Settings.",
          lastFailedOperation = FailedOperation.Install
        )
      }
    }
  }

  fun onHostResumed() {
    val refreshedInstalled = GitHubUpdater.getInstalledAppInfo(context)
    _uiState.update { it.copy(installed = refreshedInstalled) }

    if (awaitingPermissionReturn) {
      awaitingPermissionReturn = false
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()) {
        _uiState.update { it.copy(requiresUnknownAppsPermission = false) }
        if (_uiState.value.isValidatedReady) {
          launchSystemInstaller()
        }
        return
      } else {
        _uiState.update {
          it.copy(
            requiresUnknownAppsPermission = true,
            statusMessage = "Enable 'Install unknown apps' to continue"
          )
        }
        return
      }
    }

    val currentRel = _uiState.value.latestRelease
    if (currentRel != null && !isReleaseNewerThanInstalled(refreshedInstalled, currentRel)) {
      awaitingInstallReturn = false
      clearPartialFiles(keepFinalApk = false)
      _uiState.update {
        it.copy(
          stage = UpdateStage.UpToDate,
          installed = refreshedInstalled,
          subtitleMessage = "You're running the latest AURIX release",
          statusMessage = "You are on the latest version (v${refreshedInstalled.versionName})",
          progress = 0f,
          downloadedBytes = 0L,
          totalBytes = 0L,
          speedBytesPerSec = 0L,
          isPaused = false,
          canResumePartial = false,
          isValidatedReady = false,
          validatedApkPath = null,
          errorMessage = null
        )
      }
      return
    }

    if (awaitingInstallReturn) {
      awaitingInstallReturn = false
      val targetLabel = _uiState.value.latestRelease?.tagName ?: "v${refreshedInstalled.versionName}"
      _uiState.update {
        it.copy(
          stage = UpdateStage.Done,
          installed = refreshedInstalled,
          subtitleMessage = "Installer finished — tap Restart App to apply",
          statusMessage = "Ready to restart ($targetLabel)",
          progress = 1f,
          errorMessage = null
        )
      }
    }
  }

  fun openReleasePage(hostContext: Context = context) {
    val targetUrl = _uiState.value.latestRelease?.releasePageUrl?.takeIf { it.isNotBlank() }
      ?: DEFAULT_RELEASE_PAGE_URL
    try {
      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      hostContext.startActivity(intent)
    } catch (_: Exception) {
      _uiState.update {
        it.copy(
          statusMessage = "No browser app found to open release page"
        )
      }
    }
  }

  fun restartApp(hostContext: Context = context) {
    runCatching {
      val launchIntent = hostContext.packageManager.getLaunchIntentForPackage(hostContext.packageName)
      if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        hostContext.startActivity(launchIntent)
        Runtime.getRuntime().exit(0)
      }
    }.onFailure { err ->
      _uiState.update {
        it.copy(
          stage = UpdateStage.Error,
          statusMessage = err.localizedMessage ?: "Unable to restart app",
          errorMessage = err.localizedMessage ?: "Unable to restart app"
        )
      }
    }
  }

  private fun isAppInForeground(): Boolean {
    return runCatching {
      val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager
        ?: return true
      val appProcess = am.runningAppProcesses?.firstOrNull { it.processName == context.packageName }
        ?: return true
      appProcess.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND ||
        appProcess.importance == android.app.ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
    }.getOrDefault(true)
  }

  private fun classifyDownloadError(e: Throwable): UpdateDownloadErrorKind {
    if (e is ApkHttpStatusException) {
      return when {
        e.statusCode == 404 -> UpdateDownloadErrorKind.Http404ReleaseBuilding
        e.statusCode in 500..599 -> UpdateDownloadErrorKind.Server5xx
        else -> UpdateDownloadErrorKind.Generic
      }
    }
    val raw = e.message.orEmpty()
    return when {
      raw.contains("HTTP 404", ignoreCase = true) || raw.contains(" 404", ignoreCase = true) -> {
        android.util.Log.w("UpdateManager", "Download failed with HTTP 404 (intercepted): $raw")
        UpdateDownloadErrorKind.Http404ReleaseBuilding
      }
      Regex("HTTP\\s+5\\d\\d", RegexOption.IGNORE_CASE).containsMatchIn(raw) -> {
        android.util.Log.w("UpdateManager", "Download failed with HTTP 5xx (intercepted): $raw")
        UpdateDownloadErrorKind.Server5xx
      }
      e is UnknownHostException || e is ConnectException || e is java.net.NoRouteToHostException || !isNetworkAvailable() ->
        UpdateDownloadErrorKind.NoInternet
      e is SocketTimeoutException || (e is java.io.InterruptedIOException && raw.contains("timeout", ignoreCase = true)) ->
        UpdateDownloadErrorKind.Timeout
      else -> {
        if (raw.isNotBlank()) {
          android.util.Log.w("UpdateManager", "Download failed: $raw", e)
        }
        UpdateDownloadErrorKind.Generic
      }
    }
  }

  private fun localizedErrorString(kind: UpdateDownloadErrorKind): String {
    val resId = when (kind) {
      UpdateDownloadErrorKind.Http404ReleaseBuilding -> R.string.update_error_404_building
      UpdateDownloadErrorKind.NoInternet -> R.string.update_error_no_internet
      UpdateDownloadErrorKind.Timeout -> R.string.update_error_timeout
      UpdateDownloadErrorKind.Server5xx -> R.string.update_error_server_5xx
      UpdateDownloadErrorKind.Generic,
      UpdateDownloadErrorKind.None,
      UpdateDownloadErrorKind.Custom -> R.string.update_error_generic
    }
    return runCatching {
      val persistedLang = LocaleHelper.getPersistedLanguage(context)
      val localizedCtx = LocaleHelper.wrapBaseContext(context, persistedLang)
      localizedCtx.getString(resId)
    }.getOrElse {
      val enCtx = LocaleHelper.wrapBaseContext(context, LocaleHelper.LANG_EN)
      val kmCtx = LocaleHelper.wrapBaseContext(context, LocaleHelper.LANG_KM)
      "${enCtx.getString(resId)}\n${kmCtx.getString(resId)}"
    }
  }

  private fun mapErrorMessage(e: Throwable): String {
    val kind = classifyDownloadError(e)
    return localizedErrorString(kind)
  }

  private class ApkHttpStatusException(val statusCode: Int, val apkUrl: String) :
    IOException("APK HTTP $statusCode")

  private class LowStorageException(message: String) : IOException(message)
}

object UpdateManagerHolder {
  private val appScope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Main.immediate)

  @Volatile
  private var instance: UpdateManager? = null

  fun getInstance(context: Context): UpdateManager {
    return instance ?: synchronized(this) {
      instance ?: UpdateManager(
        context = context.applicationContext,
        scope = appScope
      ).also { instance = it }
    }
  }
}
