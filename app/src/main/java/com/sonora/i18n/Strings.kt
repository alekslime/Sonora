package com.sonora.i18n

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * Text in the phone's (or Spindle's own) language, from anywhere: screens,
 * toasts, the notification and Android Auto. Reads through the
 * application's resources each time, so a language change shows up as
 * soon as the screen is rebuilt.
 */
object Strings {
    @Volatile private var app: Application? = null

    fun init(application: Application) {
        app = application
    }

    internal fun context(): Context = checkNotNull(app) { "Strings.init was not called" }

    /** The languages Spindle speaks, as in res/xml/locales_config.xml. */
    val LANGUAGES = listOf("en", "de", "es", "sq")

    /** The language in use, named in itself ("Deutsch", "Shqip"). */
    fun currentLanguageName(): String {
        val locale = context().resources.configuration.locales[0]
        val tag = locale.language.takeIf { it in LANGUAGES } ?: "en"
        val own = Locale.forLanguageTag(tag)
        return own.getDisplayLanguage(own).replaceFirstChar { it.titlecase(own) }
    }

    /** Android 13+ has a per-app language page; older phones get the system one. */
    fun openLanguageSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", context.packageName, null))
        } else {
            Intent(Settings.ACTION_LOCALE_SETTINGS)
        }
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** A translated string, with format arguments if it has any. */
fun tr(@StringRes id: Int, vararg args: Any): String =
    if (args.isEmpty()) Strings.context().getString(id) else Strings.context().getString(id, *args)

/** A translated count: "1 song", "4 songs", in each language's own plural rules. */
fun trCount(@PluralsRes id: Int, count: Int, vararg args: Any): String =
    Strings.context().resources.getQuantityString(id, count, *(listOf<Any>(count) + args.toList()).toTypedArray())
