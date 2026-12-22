package com.example

import com.example.data.M3uPlaylistCodec
import com.example.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class M3uPlaylistCodecTest {

  @Test
  fun parseM3u_extendedFormat_extractsTitleArtistDurationAndStreams() {
    val raw = """
      #EXTM3U
      #PLAYLIST:Late Night Phonks
      #EXTINF:224,MAFIA - MONTAGEM ZORA (Slowed)
      #EXTALBUMARTURL:https://cdn.example.com/zora.jpg
      C:\Users\Aurix\Music\MAFIA%20-%20MONTAGEM%20ZORA%20(Slowed).mp3
      #EXTINF:198.4,LXMINAL – Cool for the Summer
      https://stream.example.com/tracks/cool_for_the_summer.m4a
      /storage/emulated/0/Music/Faberlique_-_Flight_Electro_Soda.flac
    """.trimIndent()

    val parsed = M3uPlaylistCodec.parseM3u(rawContent = raw, fallbackPlaylistName = "ignored.m3u8")

    assertEquals("Late Night Phonks", parsed.playlistTitle)
    assertEquals(3, parsed.entries.size)

    assertEquals("MAFIA", parsed.entries[0].artist)
    assertEquals("MONTAGEM ZORA (Slowed)", parsed.entries[0].title)
    assertEquals(224L, parsed.entries[0].durationSeconds)
    assertEquals("https://cdn.example.com/zora.jpg", parsed.entries[0].artworkUrl)

    assertEquals("LXMINAL", parsed.entries[1].artist)
    assertEquals("Cool for the Summer", parsed.entries[1].title)
    assertEquals(198L, parsed.entries[1].durationSeconds)

    assertEquals("Faberlique", parsed.entries[2].artist)
    assertEquals("Flight Electro Soda", parsed.entries[2].title)
  }

  @Test
  fun matchTracksToLibrary_matchesLocalSongsByFileNameTitleArtistAndPreservesRemoteStreams() {
    val localSong1 = Song(
      id = "local_1",
      title = "MONTAGEM ZORA (Slowed)",
      artist = "MAFIA",
      artworkUrl = "",
      durationSeconds = 224L,
      fullDurationSeconds = 224L,
      streamUrl = "content://media/external/audio/media/101",
      source = "LOCAL"
    )
    val localSong2 = Song(
      id = "local_2",
      title = "Flight Electro Soda",
      artist = "Faberlique",
      artworkUrl = "",
      durationSeconds = 239L,
      fullDurationSeconds = 239L,
      streamUrl = "file:///storage/emulated/0/Music/Faberlique_-_Flight_Electro_Soda.flac",
      source = "LOCAL"
    )

    val m3u = """
      #EXTM3U
      #PLAYLIST:My Mix
      #EXTINF:224,MAFIA - MONTAGEM ZORA (Slowed)
      D:\Music\MONTAGEM_ZORA.mp3
      #EXTINF:239,Faberlique - Flight Electro Soda
      /other/folder/Faberlique_-_Flight_Electro_Soda.flac
      #EXTINF:185,DJ Horizon - Neon Pulse
      https://radio.example.com/neon_pulse.mp3
      #EXTINF:200,Missing Artist - Missing Track
      /storage/emulated/0/Music/does_not_exist.mp3
    """.trimIndent()

    val parsed = M3uPlaylistCodec.parseM3u(m3u)
    val resolution = M3uPlaylistCodec.matchTracksToLibrary(parsed, listOf(localSong1, localSong2))

    assertEquals("My Mix", resolution.playlistTitle)
    assertEquals(2, resolution.matchedCount)
    assertEquals(1, resolution.externalStreamCount)
    assertEquals(1, resolution.unmatchedCount)
    assertEquals(3, resolution.resolvedSongs.size)
    assertEquals("local_1", resolution.resolvedSongs[0].id)
    assertEquals("local_2", resolution.resolvedSongs[1].id)
    assertEquals("M3U", resolution.resolvedSongs[2].source)
    assertEquals("https://radio.example.com/neon_pulse.mp3", resolution.resolvedSongs[2].streamUrl)
  }

  @Test
  fun serializeToM3u8_roundTripsPlaylistMetadataAndTracks() {
    val songs = listOf(
      Song(
        id = "s1",
        title = "Night Drive",
        artist = "Kairo",
        artworkUrl = "https://cdn.example.com/night_drive.jpg",
        durationSeconds = 210L,
        fullDurationSeconds = 210L,
        streamUrl = "file:///storage/emulated/0/Music/night_drive.mp3",
        source = "LOCAL"
      ),
      Song(
        id = "s2",
        title = "City Rain",
        artist = "Unknown Artist",
        artworkUrl = "",
        durationSeconds = 180L,
        fullDurationSeconds = 180L,
        streamUrl = "",
        source = "LOCAL"
      )
    )

    val serialized = M3uPlaylistCodec.serializeToM3u8("Night/Drive:Vol*1", songs)
    assertTrue(serialized.startsWith("#EXTM3U\n#PLAYLIST:Night/Drive:Vol*1\n"))
    assertTrue(serialized.contains("#EXTINF:210,Kairo - Night Drive"))
    assertTrue(serialized.contains("#EXTALBUMARTURL:https://cdn.example.com/night_drive.jpg"))
    assertTrue(serialized.contains("#EXTINF:180,City Rain"))

    val reparsed = M3uPlaylistCodec.parseM3u(serialized)
    assertEquals(2, reparsed.entries.size)
    assertEquals("Kairo", reparsed.entries[0].artist)
    assertEquals("Night Drive", reparsed.entries[0].title)
    assertEquals("City Rain", reparsed.entries[1].title)

    assertEquals("NightDriveVol1.m3u8", M3uPlaylistCodec.suggestedM3uFileName("Night/Drive:Vol*1"))
  }
}
