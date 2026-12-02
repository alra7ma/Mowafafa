package com.example.spec

/**
 * القسم 2: المصدر والاستخراج
 * - تُستخرج من نص عناصر "<p>" فقط أرقام "010xxxxxxxx": 11 خانة رقمية بالضبط،
 *   لا يسبقها ولا يليها رقم (وعلامات التنسيق ليست خانات)، بترتيب المصدر.
 * - يُحظر الاستخراج من أي موضع غير نص "<p>"، ومنه: aria-label، id، GUID، والبحث النصي الخام.
 */
object HtmlParagraphExtractor {

    private val scriptStyleCommentRegex = Regex(
        pattern = "(?is)<!--.*?-->|<script\\b[^>]*>.*?</script>|<style\\b[^>]*>.*?</style>|<noscript\\b[^>]*>.*?</noscript>|<template\\b[^>]*>.*?</template>"
    )

    private val paragraphElementRegex = Regex(
        pattern = "(?is)<p(?:\\s[^>]*)?>(.*?)</p>"
    )

    private val lineBreakTagRegex = Regex("(?is)<br\\s*/?>")
    private val htmlTagRegex = Regex("(?is)<[^>]+>")
    private val numericDecEntityRegex = Regex("&#(\\d{1,7});")
    private val numericHexEntityRegex = Regex("&#[xX]([0-9a-fA-F]{1,6});")
    private val invisibleFormatCharsRegex = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\uFEFF\\u00AD]")

    private val numberInTextRegex = Regex(
        "(?<!\\d)(?:" +
            "010\\d{8}|" +
            "010[-.\\s]\\d{4}[-.\\s]\\d{4}|" +
            "010[-.\\s]\\d{3}[-.\\s]\\d{5}|" +
            "010[-.\\s]\\d{2}[-.\\s]\\d{2}[-.\\s]\\d{2}[-.\\s]\\d{2}|" +
            "010\\d[-.\\s]\\d{3}[-.\\s]\\d{4}|" +
            "010[-.\\s]\\d{3}[-.\\s]\\d{3}[-.\\s]\\d{2}" +
            ")(?!\\d)"
    )

    private val digitsOnlyRegex = Regex("\\D")

    fun extractFromHtml(html: String): ExtractionTrace {
        if (html.isBlank()) {
            return ExtractionTrace(0, emptyList(), emptyList(), emptyList())
        }

        val sanitizedHtml = scriptStyleCommentRegex.replace(html, " ")
        val paragraphTexts = mutableListOf<String>()

        for (match in paragraphElementRegex.findAll(sanitizedHtml)) {
            val innerHtml = match.groupValues[1]
            val withBreaks = lineBreakTagRegex.replace(innerHtml, " ")
            val withoutTags = htmlTagRegex.replace(withBreaks, "")
            val decoded = decodeHtmlEntities(withoutTags)
            val cleaned = invisibleFormatCharsRegex.replace(decoded, "").trim()
            if (cleaned.isNotEmpty()) {
                paragraphTexts.add(cleaned)
            }
        }

        return extractFromParagraphTexts(paragraphTexts)
    }

    fun extractFromParagraphTexts(paragraphTexts: List<String>): ExtractionTrace {
        val rawOccurrences = mutableListOf<String>()
        val matchedRecords = mutableListOf<ParagraphMatchRecord>()
        var nonEmptyCount = 0

        for (rawParagraph in paragraphTexts) {
            val normalized = invisibleFormatCharsRegex.replace(rawParagraph, "").trim()
            if (normalized.isEmpty()) continue
            nonEmptyCount++

            val numbersInParagraph = mutableListOf<String>()
            for (match in numberInTextRegex.findAll(normalized)) {
                val digits = digitsOnlyRegex.replace(match.value, "")
                if (digits.length == 11 && digits.startsWith("010")) {
                    rawOccurrences.add(digits)
                    numbersInParagraph.add(digits)
                }
            }

            if (numbersInParagraph.isNotEmpty() && matchedRecords.size < 150) {
                matchedRecords.add(
                    ParagraphMatchRecord(
                        paragraphIndex = nonEmptyCount,
                        paragraphText = normalized.take(180),
                        extractedNumbers = numbersInParagraph
                    )
                )
            }
        }

        val uniqueNumbers = LinkedHashSet<String>(rawOccurrences).toList()

        return ExtractionTrace(
            sourceParagraphCount = nonEmptyCount,
            rawOccurrences = rawOccurrences,
            uniqueNumbers = uniqueNumbers,
            matchedParagraphRecords = matchedRecords
        )
    }

    private fun decodeHtmlEntities(input: String): String {
        if (!input.contains('&')) return input
        var text = input
            .replace("&nbsp;", " ")
            .replace("&#160;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lrm;", "")
            .replace("&rlm;", "")

        text = numericDecEntityRegex.replace(text) { mr ->
            val code = mr.groupValues[1].toIntOrNull()
            if (code != null && code in 1..0x10FFFF) {
                String(Character.toChars(code))
            } else {
                mr.value
            }
        }
        text = numericHexEntityRegex.replace(text) { mr ->
            val code = mr.groupValues[1].toIntOrNull(16)
            if (code != null && code in 1..0x10FFFF) {
                String(Character.toChars(code))
            } else {
                mr.value
            }
        }
        return text
    }
}
