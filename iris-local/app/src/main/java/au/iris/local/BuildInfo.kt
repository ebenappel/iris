package au.iris.local

object BuildInfo {
    val label: String
        get() = "Iris Local v${BuildConfig.VERSION_NAME} (${BuildConfig.GIT_SHA} \u00b7 ${BuildConfig.BUILD_TIME})"
}
