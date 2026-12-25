package io.github.shoalapps.swordfish

import android.content.Context
import androidx.compose.runtime.Composable
import io.github.shoalapps.common.ui.AppLanguage as Shared
import org.json.JSONArray
import java.util.Locale

/**
 * CuttleTube's app language, handled by the shared Cuttle Apps library. The catalogues stay in this app's
 * assets (i18n/), and the English phrases stay here so the catalogue extractor still finds them.
 */
object AppLanguage {
    fun init(context: Context) = Shared.init(context)
    fun chosen(context: Context): String = Shared.chosen(context)
    fun wrap(base: Context): Context = Shared.wrap(base)
    fun set(context: Context, tag: String) = Shared.set(context, tag)
    fun translate(text: String): String = Shared.translate(text)
    fun translate(context: Context, text: String, tag: String): String = Shared.translate(context, text, tag)

    @Composable
    fun text(source: String): String = Shared.text(source)

    /** A language's own name for itself, or the choice to follow the phone when [tag] is blank. */
    fun name(tag: String): String =
        if (tag.isBlank()) translate("Follow system language")
        else Locale.forLanguageTag(tag).let { it.getDisplayName(it).replaceFirstChar { c -> c.titlecase(it) } }

    /** Every language the app comes in, in the order of their names. */
    fun available(context: Context): List<String> = runCatching {
        val list = JSONArray(context.assets.open("i18n/languages.json").bufferedReader().use { it.readText() })
        (0 until list.length()).map(list::getString)
    }.getOrDefault(listOf("en-GB")).sortedBy(::name)

    val notice: String get() = translate("Some translations are automatic. Untranslated text appears in English.")
}
