// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.preferences

import java.io.File

internal fun resolveRestoreFile(root: File, entryName: String): File? {
    if (entryName.isBlank() || entryName.startsWith('/') || entryName.startsWith('\\')) return null
    val canonicalRoot = root.canonicalFile
    val candidate = File(canonicalRoot, entryName).canonicalFile
    val rootPath = canonicalRoot.path.trimEnd(File.separatorChar)
    return candidate.takeIf { it.path.startsWith(rootPath + File.separator) }
}
