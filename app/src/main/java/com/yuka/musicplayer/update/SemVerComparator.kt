package com.yuka.musicplayer.update

/**
 * Pure semantic version comparator supporting pre-release suffix ordering (alpha < beta < rc < stable).
 */
object SemVerComparator {

    private val PRE_RELEASE_TOKEN_REGEX = Regex("([a-zA-Z]+)|(\\d+)")

    /**
     * Compares pre-release suffix with natural number ordering and tier ranking.
     * e.g. "beta10" > "beta2", "rc1" > "beta5"
     */
    fun comparePreReleaseSuffix(remote: String, current: String): Int {
        val remoteTokens = PRE_RELEASE_TOKEN_REGEX.findAll(remote).map { it.value }.toList()
        val currentTokens = PRE_RELEASE_TOKEN_REGEX.findAll(current).map { it.value }.toList()

        val maxLen = maxOf(remoteTokens.size, currentTokens.size)
        for (i in 0 until maxLen) {
            val rToken = remoteTokens.getOrNull(i) ?: return -1
            val cToken = currentTokens.getOrNull(i) ?: return 1

            val rNum = rToken.toLongOrNull()
            val cNum = cToken.toLongOrNull()

            if (rNum != null && cNum != null) {
                if (rNum != cNum) return rNum.compareTo(cNum)
            } else {
                val rRank = rankPreReleaseType(rToken)
                val cRank = rankPreReleaseType(cToken)
                if (rRank != 0 && cRank != 0 && rRank != cRank) {
                    return rRank.compareTo(cRank)
                }
                val textComp = rToken.compareTo(cToken, ignoreCase = true)
                if (textComp != 0) return textComp
            }
        }
        return 0
    }

    private fun rankPreReleaseType(token: String): Int {
        return when (token.lowercase()) {
            "alpha" -> 1
            "beta" -> 2
            "rc" -> 3
            else -> 0
        }
    }

    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val cleanRemote = remoteTag.trim().removePrefix("v").removePrefix("V")
        val cleanCurrent = currentVersion.trim().removePrefix("v").removePrefix("V")

        if (cleanRemote.equals(cleanCurrent, ignoreCase = true)) {
            return false
        }

        val remoteParts = cleanRemote.split("-", limit = 2)
        val currentParts = cleanCurrent.split("-", limit = 2)

        val remoteNums = remoteParts[0].split(".").mapNotNull { it.toIntOrNull() }
        val currentNums = currentParts[0].split(".").mapNotNull { it.toIntOrNull() }

        val maxLen = maxOf(remoteNums.size, currentNums.size)
        for (i in 0 until maxLen) {
            val r = remoteNums.getOrElse(i) { 0 }
            val c = currentNums.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }

        val remoteSuffix = remoteParts.getOrNull(1)
        val currentSuffix = currentParts.getOrNull(1)

        if (remoteSuffix == null && currentSuffix != null) return true
        if (remoteSuffix != null && currentSuffix == null) return false
        if (remoteSuffix != null && currentSuffix != null) {
            return comparePreReleaseSuffix(remoteSuffix, currentSuffix) > 0
        }

        return false
    }
}
