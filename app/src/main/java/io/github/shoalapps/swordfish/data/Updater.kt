package io.github.shoalapps.swordfish.data

import io.github.shoalapps.common.update.GitHubUpdater
import io.github.shoalapps.swordfish.Addresses

/**
 * Keeps CuttleTube up to date from its GitHub Releases, with the shared library's updater.
 * The file keeps its old name, which every release has.
 */
object Updater : GitHubUpdater(Addresses.REPOSITORY, "Angelfish.apk")
