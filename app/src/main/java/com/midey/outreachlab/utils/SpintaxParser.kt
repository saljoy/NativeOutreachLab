package com.midey.outreachlab.utils

import kotlin.random.Random

object SpintaxParser {

    private val SPINTAX_REGEX = Regex("\\{([^{}]+?)\\}")

    /**
     * Parses a string containing spintax blocks (e.g. "{Hi|Hello|Hey}") and picks a random choice for each block.
     * Blocks without a pipe '|' (e.g. "{email}", "{domain}") are left intact as token variables.
     */
    fun parse(text: String, random: Random = Random.Default): String {
        var current = text
        var match = SPINTAX_REGEX.find(current)

        while (match != null) {
            val fullMatch = match.value
            val content = match.groupValues[1]

            // If it contains '|', it's a spintax group to spin
            if (content.contains("|")) {
                val options = content.split("|")
                val choice = options[random.nextInt(options.size)]
                current = current.replaceFirst(fullMatch, choice)
            } else {
                // Temporary token marker to prevent matching again in loop
                current = current.replaceFirst(fullMatch, "___TOKEN___${content}___ENDTOKEN___")
            }
            match = SPINTAX_REGEX.find(current)
        }

        // Restore token variables like {email}, {domain}
        return current.replace(Regex("___TOKEN___(.*?)___ENDTOKEN___")) { "{${it.groupValues[1]}}" }
    }
}
