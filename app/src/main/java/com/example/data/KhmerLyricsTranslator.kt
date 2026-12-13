package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Locale

data class KhmerTranslationBatchResult(
  val translationsByLineIndex: Map<Int, String> = emptyMap(),
  val isPlaceholder: Boolean = false,
  val alreadyKhmerCount: Int = 0,
  val translatedCount: Int = 0,
  val noticeMessage: String? = null
)

/**
 * Single abstraction for translating synced/plain song lyrics into Khmer (ខ្មែរ).
 * Currently backed by [PlaceholderKhmerLyricsTranslator] because Firebase AI Logic
 * was not enabled; can be swapped to a Firebase AI Logic implementation seamlessly.
 */
interface KhmerLyricsTranslatorRepository {
  val requiresFirebaseAiNotice: Boolean

  suspend fun translateLinesToKhmer(
    songTitle: String,
    artist: String,
    lines: List<String>
  ): KhmerTranslationBatchResult
}

/**
 * Placeholder implementation used when Firebase setup is declined.
 * Returns clearly labeled sample Khmer translations while skipping lines that
 * are already written in Khmer script.
 */
class PlaceholderKhmerLyricsTranslator : KhmerLyricsTranslatorRepository {

  override val requiresFirebaseAiNotice: Boolean = true

  override suspend fun translateLinesToKhmer(
    songTitle: String,
    artist: String,
    lines: List<String>
  ): KhmerTranslationBatchResult = withContext(Dispatchers.Default) {
    if (lines.isEmpty()) {
      return@withContext KhmerTranslationBatchResult(
        isPlaceholder = true,
        noticeMessage = FIREBASE_NOTICE_EN
      )
    }

    // Brief yield so loading state renders smoothly on first request
    delay(120L)

    val mapped = LinkedHashMap<Int, String>(lines.size)
    var alreadyKhmer = 0

    lines.forEachIndexed { idx, rawLine ->
      val trimmed = rawLine.trim()
      if (trimmed.isEmpty() || isInstrumentalMarker(trimmed)) {
        return@forEachIndexed
      }
      if (isPredominantlyKhmer(trimmed)) {
        alreadyKhmer += 1
        return@forEachIndexed
      }
      mapped[idx] = buildLabeledSampleKhmerLine(trimmed)
    }

    KhmerTranslationBatchResult(
      translationsByLineIndex = mapped,
      isPlaceholder = true,
      alreadyKhmerCount = alreadyKhmer,
      translatedCount = mapped.size,
      noticeMessage = FIREBASE_NOTICE_EN
    )
  }

  private fun isInstrumentalMarker(text: String): Boolean {
    val cleaned = text.replace(Regex("[\\s•·♪♫*~\\-_.()\\[\\]]+"), "")
    return cleaned.isEmpty() || cleaned.equals("instrumental", ignoreCase = true)
  }

  private fun isPredominantlyKhmer(text: String): Boolean {
    var khmerChars = 0
    var letterChars = 0
    for (ch in text) {
      if (ch in '\u1780'..'\u17FF' || ch in '\u19E0'..'\u19FF') {
        khmerChars++
        letterChars++
      } else if (ch.isLetter()) {
        letterChars++
      }
    }
    return letterChars > 0 && (khmerChars.toFloat() / letterChars.toFloat()) >= 0.45f
  }

  private fun buildLabeledSampleKhmerLine(sourceLine: String): String {
    val lower = sourceLine.lowercase(Locale.ROOT)
    val phraseMatch = SAMPLE_PHRASE_MAP.entries.firstOrNull { (key, _) ->
      lower.contains(key)
    }?.value
    val sampleKhmer = phraseMatch ?: "ការបកប្រែគំរូជាភាសាខ្មែរ"
    return "[គំរូ] $sampleKhmer"
  }

  companion object {
    const val FIREBASE_NOTICE_EN =
      "Sample Khmer preview — Live AI lyrics translation requires Firebase AI Logic."

    private val SAMPLE_PHRASE_MAP: Map<String, String> = linkedMapOf(
      "i love you" to "ខ្ញុំស្រឡាញ់អ្នក",
      "love you" to "ស្រឡាញ់អ្នក",
      "miss you" to "នឹកអ្នកខ្លាំងណាស់",
      "don't go" to "កុំទៅចោលខ្ញុំអី",
      "stay with me" to "នៅជាមួយខ្ញុំផង",
      "tonight" to "យប់នេះជាមួយគ្នា",
      "forever" to "ជារៀងរហូតទៅ",
      "my heart" to "បេះដូងរបស់ខ្ញុំ",
      "broken heart" to "បេះដូងឈឺចាប់",
      "remember" to "ចងចាំគ្រាដែលយើងធ្លាប់មាន",
      "dream" to "សុបិនដ៏ស្រស់ស្អាត",
      "alone" to "នៅតែម្នាក់ឯង",
      "sky" to "មេឃដ៏ធំល្វឹងល្វើយ",
      "star" to "ផ្កាយភ្លឺចែងចាំងលើមេឃ",
      "rain" to "ភ្លៀងធ្លាក់យ៉ាងត្រជាក់",
      "night" to "រាត្រីដ៏ស្ងប់ស្ងាត់",
      "morning" to "ព្រឹកព្រលឹមដ៏ស្រស់ស្រាយ",
      "goodbye" to "លាហើយគ្រាដ៏សែននឹក",
      "baby" to "មាសស្នេហ៍របស់បង",
      "dance" to "រាំលេងតាមចង្វាក់ភ្លេង",
      "music" to "សំឡេងភ្លេងបន្លឺឡើង",
      "tears" to "ទឹកភ្នែកហូរស្រក់",
      "smile" to "ស្នាមញញឹមដ៏កក់ក្តៅ",
      "time" to "ពេលវេលាចេះតែកន្លងផុតទៅ",
      "feel" to "អារម្មណ៍ក្នុងចិត្តពេលនេះ",
      "home" to "ត្រឡប់ទៅផ្ទះវិញ",
      "hold me" to "ឱបខ្ញុំឱ្យជាប់ផង",
      "light" to "ពន្លឺចាំងចូលក្នុងចិត្ត",
      "dark" to "ក្នុងភាពងងឹតស្ងាត់ឈឹង",
      "love" to "ក្តីស្រឡាញ់ដ៏ជ្រាលជ្រៅ",
      "heart" to "ក្នុងជម្រៅបេះដូង",
      "you" to "អំពីរូបអ្នកក្នុងចិត្តខ្ញុំ"
    )
  }
}
