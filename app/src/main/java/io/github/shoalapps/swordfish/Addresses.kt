package io.github.shoalapps.swordfish

/**
 * Every web address of ours that the app opens. They follow the repository the build came from, so
 * renaming the GitHub organisation or this repository needs no change here, only a new build.
 * GitHub forwards old repository addresses by itself, but not old github.io ones.
 */
object Addresses {
    /** Without the scheme, as Settings shows it. */
    const val SOURCE = "github.com/${BuildConfig.REPOSITORY}"
    const val SITE = BuildConfig.SITE

    const val REPOSITORY = "https://$SOURCE"
    const val WEBSITE = "https://$SITE/"
    const val APPS = "$WEBSITE#apps"
    const val PRIVACY = "${WEBSITE}privacy.html"
    const val LEGAL = "${WEBSITE}legal.html"
    const val INSTALLER = "https://github.com/${BuildConfig.OWNER}/shoal/releases/latest/download/Shoal.apk"
}
