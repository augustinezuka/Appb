package com.example.domain

data class ParsedRepoRef(
    val owner: String,
    val name: String,
    val branchHint: String? = null
)

object RepoUrlParser {

    private val HTTPS_REGEX = Regex(
        """^(?:https?://)?(?:www\.)?github\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+?)(?:\.git)?(?:/tree/([^/?#]+))?(?:/.*)?/?$"""
    )
    private val SSH_REGEX = Regex(
        """^git@github\.com:([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+?)(?:\.git)?/?$"""
    )
    private val SHORTHAND_REGEX = Regex(
        """^([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+?)(?:\.git)?$"""
    )

    fun parse(rawInput: String): ParsedRepoRef? {
        val cleaned = rawInput.trim().removeSuffix("/")
        if (cleaned.isEmpty()) return null

        HTTPS_REGEX.matchEntire(cleaned)?.let { m ->
            return ParsedRepoRef(
                owner = m.groupValues[1],
                name = m.groupValues[2].removeSuffix(".git"),
                branchHint = m.groupValues[3].takeIf { it.isNotBlank() }
            )
        }
        SSH_REGEX.matchEntire(cleaned)?.let { m ->
            return ParsedRepoRef(
                owner = m.groupValues[1],
                name = m.groupValues[2].removeSuffix(".git")
            )
        }
        SHORTHAND_REGEX.matchEntire(cleaned)?.let { m ->
            return ParsedRepoRef(
                owner = m.groupValues[1],
                name = m.groupValues[2].removeSuffix(".git")
            )
        }
        return null
    }
}
