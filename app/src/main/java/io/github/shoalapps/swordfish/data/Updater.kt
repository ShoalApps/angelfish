package io.github.shoalapps.swordfish.data

import io.github.shoalapps.common.update.GitHubUpdater
import io.github.shoalapps.swordfish.Addresses

/**
 * Keeps CuttleTube up to date from its GitHub Releases, with the shared library's updater.
 */
object Updater : GitHubUpdater(Addresses.REPOSITORY, "CuttleTube.apk")
