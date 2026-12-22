package com.example.localization

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.LayoutDirection
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.models.formatPkr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.aquaFlowLanguageDataStore by preferencesDataStore(name = "aquaflow_language_prefs")

enum class AppLanguage(
  val code: String,
  val nativeName: String,
  val shortBadge: String,
  val layoutDirection: LayoutDirection,
) {
  ENGLISH(
    code = "en",
    nativeName = "English",
    shortBadge = "EN",
    layoutDirection = LayoutDirection.Ltr,
  ),
  URDU(
    code = "ur",
    nativeName = "اردو",
    shortBadge = "اردو",
    layoutDirection = LayoutDirection.Rtl,
  ),
  ROMAN_URDU(
    code = "roman_ur",
    nativeName = "Roman Urdu",
    shortBadge = "Roman",
    layoutDirection = LayoutDirection.Ltr,
  );

  val isRtl: Boolean
    get() = layoutDirection == LayoutDirection.Rtl

  companion object {
    fun fromCode(raw: String?): AppLanguage =
      entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: ENGLISH
  }
}

object LanguagePreferencesRepository {
  private val KEY_LANGUAGE_CODE = stringPreferencesKey("selected_language_code")

  suspend fun readLanguage(context: Context): AppLanguage {
    val prefs = context.applicationContext.aquaFlowLanguageDataStore.data.first()
    return AppLanguage.fromCode(prefs[KEY_LANGUAGE_CODE])
  }

  suspend fun saveLanguage(context: Context, language: AppLanguage) {
    context.applicationContext.aquaFlowLanguageDataStore.edit { prefs ->
      prefs[KEY_LANGUAGE_CODE] = language.code
    }
  }
}

/**
 * Process-wide reactive language holder backed by DataStore Preferences.
 * Switching language updates Compose UI instantaneously without Activity restart.
 */
object AppLanguageState {
  private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _currentLanguage = MutableStateFlow(AppLanguage.ENGLISH)
  val currentLanguage: StateFlow<AppLanguage> = _currentLanguage.asStateFlow()

  @Volatile
  private var initialized: Boolean = false

  val currentStrings: AppStrings
    get() = stringsFor(_currentLanguage.value)

  fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.URDU -> UrduStrings
    AppLanguage.ROMAN_URDU -> RomanUrduStrings
  }

  suspend fun initialize(context: Context) {
    if (initialized) return
    val saved = runCatching { LanguagePreferencesRepository.readLanguage(context) }
      .getOrDefault(AppLanguage.ENGLISH)
    _currentLanguage.value = saved
    initialized = true
  }

  fun setLanguage(language: AppLanguage, context: Context? = null) {
    _currentLanguage.value = language
    initialized = true
    if (context != null) {
      val appCtx = context.applicationContext
      persistenceScope.launch {
        runCatching { LanguagePreferencesRepository.saveLanguage(appCtx, language) }
      }
    }
  }

  suspend fun setLanguageAndPersist(language: AppLanguage, context: Context) {
    _currentLanguage.value = language
    initialized = true
    LanguagePreferencesRepository.saveLanguage(context.applicationContext, language)
  }

  fun resetForTest(language: AppLanguage = AppLanguage.ENGLISH) {
    _currentLanguage.value = language
    initialized = false
  }
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }
val LocalAppStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }
val LocalOnLanguageChange = staticCompositionLocalOf<(AppLanguage) -> Unit> { {} }

@Composable
fun appStrings(): AppStrings = LocalAppStrings.current

/**
 * Isolates LTR tokens (numbers, PKR amounts, dates, times, phone numbers, emails, IDs)
 * inside RTL Urdu text so digits and punctuation never reverse visually.
 */
fun bidiLtr(text: String, language: AppLanguage = AppLanguageState.currentLanguage.value): String {
  if (text.isEmpty() || !language.isRtl) return text
  return "\u2066$text\u2069"
}

fun formatBidiPkr(amount: Double, language: AppLanguage = AppLanguageState.currentLanguage.value): String =
  bidiLtr(formatPkr(amount), language)
