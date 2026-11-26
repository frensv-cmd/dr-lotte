package nl.drlotte.app

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Launcher icon choice, implemented with activity-aliases in the manifest. */
enum class AppIcon(val alias: String, val label: String, val description: String, val background: Int, val foreground: Int) {
    CLASSIC(".LauncherClassic", "Klassiek", "Het icoon van Rustpunt 2.0: zon en een rustig gezichtje.",
        R.drawable.ic_classic_background, R.drawable.ic_classic_foreground),
    NIGHT(".LauncherNight", "Nacht", "Hetzelfde gezichtje, met de maan op een nachtblauwe lucht.",
        R.drawable.ic_night_background, R.drawable.ic_night_foreground),
    CALM(".LauncherCalm", "Rustig", "De groene ademcirkel van Dr. Lotte 3.0.",
        R.drawable.ic_calm_background, R.drawable.ic_calm_foreground);

    companion object {
        fun byName(name: String) = entries.firstOrNull { it.name == name } ?: CLASSIC

        fun apply(context: Context, icon: AppIcon) {
            val pm = context.packageManager
            for (i in entries) {
                val state = if (i == icon) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                runCatching {
                    pm.setComponentEnabledSetting(
                        ComponentName(context.packageName, context.packageName + i.alias),
                        state, PackageManager.DONT_KILL_APP,
                    )
                }
            }
        }
    }
}
