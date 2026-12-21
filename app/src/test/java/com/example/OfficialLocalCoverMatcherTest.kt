package com.example

import com.example.data.DeezerAlbum
import com.example.data.DeezerTrack
import com.example.data.OfficialArtworkCandidate
import com.example.data.OfficialCoverQuality
import com.example.data.OfficialLocalCoverMatcher
import com.example.model.APP_ICON_ARTWORK
import com.example.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficialLocalCoverMatcherTest {

  @Test
  fun `needsOfficialArtwork detects blank and app icon placeholders`() {
    assertTrue(OfficialLocalCoverMatcher.needsOfficialArtwork(""))
    assertTrue(OfficialLocalCoverMatcher.needsOfficialArtwork("   "))
    assertTrue(OfficialLocalCoverMatcher.needsOfficialArtwork(null))
    assertTrue(OfficialLocalCoverMatcher.needsOfficialArtwork(APP_ICON_ARTWORK))
    assertFalse(OfficialLocalCoverMatcher.needsOfficialArtwork("file:///data/user/0/com.aurix.music/files/covers/art.jpg"))
  }

  @Test
  fun `upgradeItunesArtworkUrl promotes to 600x600 https`() {
    val upgraded = OfficialLocalCoverMatcher.upgradeItunesArtworkUrl(
      "http://is1-ssl.mzstatic.com/image/thumb/Music/100x100bb.jpg"
    )
    assertEquals("https://is1-ssl.mzstatic.com/image/thumb/Music/600x600bb.jpg", upgraded)
  }

  @Test
  fun `extractDeezerArtworkUrl prefers cover_xl over smaller covers`() {
    val track = DeezerTrack(
      id = 1L,
      title = "Time To Rise",
      album = DeezerAlbum(
        title = "Single",
        coverMedium = "http://cdn-images.dzcdn.net/images/cover/med.jpg",
        coverBig = "http://cdn-images.dzcdn.net/images/cover/big.jpg",
        coverXl = "http://cdn-images.dzcdn.net/images/cover/xl.jpg"
      )
    )
    assertEquals(
      "https://cdn-images.dzcdn.net/images/cover/xl.jpg",
      OfficialLocalCoverMatcher.extractDeezerArtworkUrl(track)
    )
  }

  @Test
  fun `buildVerificationProbeSong splits Artist - Title filenames when artist is Unknown Artist`() {
    val localSong = Song(
      id = "content://media/external/audio/101",
      title = "VannDa - Time To Rise (Official Video) [320kbps]",
      artist = "Unknown Artist",
      artworkUrl = "",
      durationSeconds = 216L,
      streamUrl = "content://media/external/audio/101",
      source = "Local"
    )

    val probe = OfficialLocalCoverMatcher.buildVerificationProbeSong(localSong)
    assertEquals("Time To Rise", probe.title)
    assertEquals("VannDa", probe.artist)
  }

  @Test
  fun `selectBestCandidate rejects karaoke covers and picks official release artwork`() {
    val localSong = Song(
      id = "local_1",
      title = "Blinding Lights",
      artist = "Unknown Artist",
      artworkUrl = "",
      durationSeconds = 200L,
      streamUrl = "content://audio/1",
      source = "Local"
    )

    val karaokeCandidate = OfficialArtworkCandidate(
      title = "Blinding Lights (Karaoke Version)",
      artist = "Karaoke Diamonds",
      album = "Karaoke Hits",
      artworkUrl = "https://example.com/karaoke.jpg",
      durationSeconds = 200L,
      provider = "iTunes"
    )
    val wrongArtistCandidate = OfficialArtworkCandidate(
      title = "Blinding Lights",
      artist = "Random Cover Band",
      album = "Covers",
      artworkUrl = "https://example.com/cover.jpg",
      durationSeconds = 200L,
      provider = "Deezer"
    )
    val officialCandidate = OfficialArtworkCandidate(
      title = "Blinding Lights",
      artist = "The Weeknd",
      album = "After Hours",
      artworkUrl = "https://example.com/after_hours_600x600bb.jpg",
      durationSeconds = 200L,
      provider = "iTunes"
    )

    val picked = OfficialLocalCoverMatcher.selectBestCandidate(
      originalSong = localSong,
      verifiedTitle = "Blinding Lights",
      verifiedArtist = "The Weeknd",
      candidates = listOf(karaokeCandidate, wrongArtistCandidate, officialCandidate)
    )

    assertNotNull(picked)
    assertEquals("https://example.com/after_hours_600x600bb.jpg", picked?.artworkUrl)
  }

  @Test
  fun `selectBestCandidate rejects mismatched duration beyond tolerance`() {
    val localSong = Song(
      id = "local_2",
      title = "Die With A Smile",
      artist = "Lady Gaga",
      artworkUrl = "",
      durationSeconds = 251L,
      streamUrl = "content://audio/2",
      source = "Local"
    )

    val badDurationCandidate = OfficialArtworkCandidate(
      title = "Die With A Smile",
      artist = "Lady Gaga & Bruno Mars",
      album = "Single",
      artworkUrl = "https://example.com/cover.jpg",
      durationSeconds = 95L,
      provider = "iTunes"
    )

    val picked = OfficialLocalCoverMatcher.selectBestCandidate(
      originalSong = localSong,
      verifiedTitle = "Die With A Smile",
      verifiedArtist = "Lady Gaga & Bruno Mars",
      candidates = listOf(badDurationCandidate)
    )

    assertNull(picked)
  }

  @Test
  fun `upgradeItunesArtworkUrl supports 600px HD 1200px and Ultra 3000px with fallback chain`() {
    val raw = "http://is1-ssl.mzstatic.com/image/thumb/Music126/v4/ab/cd/100x100bb.jpg"
    assertEquals(
      "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/ab/cd/1200x1200bb.jpg",
      OfficialLocalCoverMatcher.upgradeItunesArtworkUrl(raw, OfficialCoverQuality.HD_1200)
    )
    assertEquals(
      "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/ab/cd/3000x3000bb.jpg",
      OfficialLocalCoverMatcher.upgradeItunesArtworkUrl(raw, OfficialCoverQuality.ULTRA_3000)
    )

    val candidate = OfficialArtworkCandidate(
      title = "Blinding Lights",
      artist = "The Weeknd",
      album = "After Hours",
      artworkUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music126/v4/ab/cd/3000x3000bb.jpg",
      durationSeconds = 200L,
      provider = "iTunes",
      rawArtworkUrl = raw
    )
    val fallbacks = OfficialLocalCoverMatcher.resolveCandidateArtworkUrls(candidate, OfficialCoverQuality.ULTRA_3000)
    assertEquals(4, fallbacks.size)
    assertTrue(fallbacks[0].contains("3000x3000bb"))
    assertTrue(fallbacks[1].contains("1400x1400bb"))
    assertTrue(fallbacks[2].contains("1200x1200bb"))
    assertTrue(fallbacks[3].contains("600x600bb"))
  }

  @Test
  fun `rankCandidates returns multiple official cover options even for songs with existing covers`() {
    val songWithExistingCover = Song(
      id = "local_has_cover",
      title = "Starboy",
      artist = "The Weeknd",
      artworkUrl = "file:///data/user/0/com.aurix.music/files/covers/old_lowres.jpg",
      durationSeconds = 230L,
      streamUrl = "content://audio/99",
      source = "Local"
    )
    val itunesAlbum = OfficialArtworkCandidate(
      title = "Starboy",
      artist = "The Weeknd",
      album = "Starboy",
      artworkUrl = "https://is1-ssl.mzstatic.com/image/thumb/Music/3000x3000bb.jpg",
      durationSeconds = 230L,
      provider = "iTunes",
      resolutionPx = 3000
    )
    val deezerAlbum = OfficialArtworkCandidate(
      title = "Starboy",
      artist = "The Weeknd",
      album = "Starboy (Deluxe)",
      artworkUrl = "https://cdn-images.dzcdn.net/images/cover/abc/1000x1000-000000-80-0-0.jpg",
      durationSeconds = 230L,
      provider = "Deezer",
      resolutionPx = 1000
    )

    val ranked = OfficialLocalCoverMatcher.rankCandidates(
      originalSong = songWithExistingCover,
      verifiedTitle = "Starboy",
      verifiedArtist = "The Weeknd",
      candidates = listOf(deezerAlbum, itunesAlbum),
      relaxedManualMode = true
    )

    assertEquals(2, ranked.size)
    assertEquals("iTunes", ranked[0].candidate.provider)
    assertEquals("Deezer", ranked[1].candidate.provider)
  }
}
