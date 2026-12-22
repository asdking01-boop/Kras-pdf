package com.example.core

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FileFormatters {

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return if (digitGroups == 0) {
            "$bytes B"
        } else {
            String.format(Locale.US, "%.1f %s", value, units[digitGroups])
        }
    }

    fun formatDate(timestampMillis: Long, locale: Locale = Locale.getDefault()): String {
        if (timestampMillis <= 0L) return ""
        val formatter = SimpleDateFormat("MMM dd, yyyy", locale)
        return formatter.format(Date(timestampMillis))
    }

    fun formatRelativeDate(
        timestampMillis: Long,
        justNowLabel: String,
        locale: Locale = Locale.getDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (timestampMillis <= 0L) return ""
        val diff = nowMillis - timestampMillis
        return if (diff in 0L..(5L * 60L * 1000L)) {
            justNowLabel
        } else {
            formatDate(timestampMillis, locale)
        }
    }

    fun sanitizePdfFileName(rawName: String, fallback: String = "Document"): String {
        val cleaned = rawName.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .ifBlank { fallback }
        return if (cleaned.endsWith(".pdf", ignoreCase = true)) cleaned else "$cleaned.pdf"
    }

    /**
     * Converts Arabic-Indic (٠-٩) and Eastern Arabic-Indic (۰-۹) numerals to ASCII digits
     * and normalizes Arabic punctuation separators.
     */
    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - 0x06F0)).toChar())
                '،', '؛' -> sb.append(',')
                '–', '—', '−' -> sb.append('-')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Parses a 1-based user page range string such as "1-3, 5, 7-8" or "١-٣، ٥" into distinct 0-based page indices
     * preserving input order. Returns null if syntax is invalid or any page falls outside [1, totalPages].
     */
    fun parsePageRange(rangeInput: String, totalPages: Int): List<Int>? {
        if (totalPages <= 0) return null
        val trimmed = normalizeDigits(rangeInput).trim()
        if (trimmed.isEmpty()) return null

        val result = linkedSetOf<Int>()
        val parts = trimmed.split(",")
        for (rawPart in parts) {
            val part = rawPart.trim()
            if (part.isEmpty()) return null
            if (part.contains("-")) {
                val bounds = part.split("-")
                if (bounds.size != 2) return null
                val start = bounds[0].trim().toIntOrNull() ?: return null
                val end = bounds[1].trim().toIntOrNull() ?: return null
                if (start < 1 || end > totalPages || start > end) return null
                for (p in start..end) {
                    result.add(p - 1)
                }
            } else {
                val page = part.toIntOrNull() ?: return null
                if (page < 1 || page > totalPages) return null
                result.add(page - 1)
            }
        }
        return if (result.isEmpty()) null else result.toList()
    }
}
