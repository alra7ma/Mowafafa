package com.example

import com.example.spec.AcceptancePath
import com.example.spec.ClassificationRule
import com.example.spec.Group4RelationType
import com.example.spec.HtmlParagraphExtractor
import com.example.spec.PatternType
import com.example.spec.ReferenceRepository
import com.example.spec.SpecAnalyzer
import com.example.spec.UnitCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecEngineTest {

    @Test
    fun `reference repository has exactly 98 units and special categories`() {
        assertEquals(98, ReferenceRepository.allUnits.size)
        assertEquals(3, ReferenceRepository.allUnits.count { it.category == UnitCategory.SPECIAL })
        assertEquals(10, ReferenceRepository.allUnits.count { it.category == UnitCategory.SINGLE })
        assertEquals(27, ReferenceRepository.allUnits.count { it.category == UnitCategory.DOUBLE })
        assertEquals(19, ReferenceRepository.allUnits.count { it.category == UnitCategory.TRIPLE })
        assertEquals(19, ReferenceRepository.allUnits.count { it.category == UnitCategory.QUAD })
        assertEquals(10, ReferenceRepository.allUnits.count { it.category == UnitCategory.QUINT })
        assertEquals(10, ReferenceRepository.allUnits.count { it.category == UnitCategory.SEXTUPLE })

        assertEquals(UnitCategory.SPECIAL, ReferenceRepository.unitMap["010"]?.category)
        assertEquals(UnitCategory.SPECIAL, ReferenceRepository.unitMap["0100"]?.category)
        assertEquals(UnitCategory.SPECIAL, ReferenceRepository.unitMap["01000"]?.category)
    }

    @Test
    fun `html extractor only extracts 11-digit 010 numbers from p text and ignores attributes`() {
        val html = """
            <html>
              <head><script>var n = "01099999999";</script></head>
              <body>
                <div aria-label="01088888888" id="01077777777" data-guid="01066666666">01055555555</div>
                <p id="01044444444" aria-label="01033333333"><span>010</span>11112222</p>
                <p>Number: 010-2222-3333 and duplicate 01011112222</p>
                <p>Too long: 010123456789 and prefixed: 901012345678</p>
              </body>
            </html>
        """.trimIndent()

        val trace = HtmlParagraphExtractor.extractFromHtml(html)
        assertEquals(listOf("01011112222", "01022223333", "01011112222"), trace.rawOccurrences)
        assertEquals(listOf("01011112222", "01022223333"), trace.uniqueNumbers)
    }

    @Test
    fun `reference partitions and pattern checks classify accurately by priority`() {
        // 01011112222 -> P3: 010 + 1111 + 2222 -> Rule 1.1 (P3 != empty) and Pattern 4 (010AABBCCDD) -> DUAL
        val dualP3 = SpecAnalyzer.evaluateSingleNumber("01011112222")
        assertTrue(dualP3.p3.isNotEmpty())
        assertTrue(PatternType.PATTERN_4 in dualP3.matchedPatterns)
        assertEquals(AcceptancePath.DUAL, dualP3.acceptancePath)
        assertEquals(ClassificationRule.G1_1, dualP3.classificationRule)

        // 01041234123 -> No valid reference partitions, Pattern 2 only -> PATTERN_ONLY -> Rule 3.2
        val pat2Only = SpecAnalyzer.evaluateSingleNumber("01041234123")
        assertTrue(pat2Only.allPartitions.isEmpty())
        assertEquals(setOf(PatternType.PATTERN_2), pat2Only.matchedPatterns)
        assertEquals(AcceptancePath.PATTERN_ONLY, pat2Only.acceptancePath)
        assertEquals(ClassificationRule.G3_2, pat2Only.classificationRule)

        // 01012345678 -> Ascending ending -> Pattern 7 only -> Rule 2.4
        val pat7 = SpecAnalyzer.evaluateSingleNumber("01012345678")
        assertTrue(PatternType.PATTERN_7 in pat7.matchedPatterns)
        assertEquals(AcceptancePath.PATTERN_ONLY, pat7.acceptancePath)
        assertEquals(ClassificationRule.G2_4, pat7.classificationRule)

        // 01000012345 -> Pattern 1 ("010000ABCDE") and Pattern 7 ("12345") -> Rule 2.4 comes before 2.5
        val pat1And7 = SpecAnalyzer.evaluateSingleNumber("01000012345")
        assertTrue(PatternType.PATTERN_1 in pat1And7.matchedPatterns)
        assertTrue(PatternType.PATTERN_7 in pat1And7.matchedPatterns)
        assertEquals(ClassificationRule.G2_4, pat1And7.classificationRule)

        // 01000012468 -> Pattern 1 only, no P3/P4/P5 -> Rule 2.5
        val pat1Only = SpecAnalyzer.evaluateSingleNumber("01000012468")
        assertTrue(pat1Only.allPartitions.isEmpty())
        assertEquals(setOf(PatternType.PATTERN_1), pat1Only.matchedPatterns)
        assertEquals(ClassificationRule.G2_5, pat1Only.classificationRule)

        // Rule 1.4: P5 with quint unit (010 + 99999 + 3 + 4 + 5)
        val rule14 = SpecAnalyzer.evaluateSingleNumber("01099999345")
        assertEquals(ClassificationRule.G1_4, rule14.classificationRule)

        // Rule 1.5: P5 with adjacent triples (010 + 222 + 333 + 4 + 5)
        val rule15 = SpecAnalyzer.evaluateSingleNumber("01022233345")
        assertEquals(ClassificationRule.G1_5, rule15.classificationRule)

        // Rule 1.6: P5 ending with quad (010 + 12 + 3 + 4 + 6666)
        val rule16 = SpecAnalyzer.evaluateSingleNumber("01012346666")
        assertEquals(ClassificationRule.G1_6, rule16.classificationRule)

        // Rule 2.1: P5 containing non-last quad (010 + 6666 + 12 + 4 + 3)
        val rule21 = SpecAnalyzer.evaluateSingleNumber("01066661243")
        assertEquals(ClassificationRule.G2_1, rule21.classificationRule)

        // Rule 2.2: P5 with non-adjacent triples (010 + 222 + 4 + 333 + 5)
        val rule22 = SpecAnalyzer.evaluateSingleNumber("01022243335")
        assertEquals(ClassificationRule.G2_2, rule22.classificationRule)

        // Excluded number: 01024681357
        val excluded = SpecAnalyzer.evaluateSingleNumber("01024681357")
        assertEquals(AcceptancePath.EXCLUDED, excluded.acceptancePath)
        assertNull(excluded.classificationRule)
        assertFalse(excluded.isAccepted)
    }

    @Test
    fun `special 01000 is not treated as quint unit in rule 1_4`() {
        // 01000192234 -> P5: 01000(SPECIAL) + 19 + 22 + 3 + 4; no P3/P4 and no quint unit -> Rule 2.3
        val eval = SpecAnalyzer.evaluateSingleNumber("01000192234")
        assertTrue(eval.p3.isEmpty())
        assertTrue(eval.p4.isEmpty())
        assertTrue(eval.p5.isNotEmpty())
        assertEquals(ClassificationRule.G2_3, eval.classificationRule)
    }

    @Test
    fun `group 4 relations compute maximal chains, pairs inside chains, and step-10 progressions with carry`() {
        val html = """
            <p>01000009999</p>
            <p>01000010000</p>
            <p>01000010001</p>
            <p>01000010010</p>
            <p>01000010020</p>
        """.trimIndent()
        val trace = HtmlParagraphExtractor.extractFromHtml(html)
        val result = SpecAnalyzer.analyze(trace, "test")

        assertEquals(5, result.acceptedNumbers.size)
        val chains = result.group4Relations.filter { it.type == Group4RelationType.CHAIN_DIFF_1 }
        val pairs = result.group4Relations.filter { it.type == Group4RelationType.PAIR_DIFF_1 }
        val step10 = result.group4Relations.filter { it.type == Group4RelationType.RELATION_DIFF_10 }

        assertEquals(1, chains.size)
        assertEquals(listOf("01000009999", "01000010000", "01000010001"), chains.first().members)

        // Pairs include pairs inside the chain: (9999, 10000) and (10000, 10001)
        assertEquals(2, pairs.size)

        // Step-10 maximal progression: 10000 -> 10010 -> 10020
        assertEquals(1, step10.size)
        assertEquals(listOf("01000010000", "01000010010", "01000010020"), step10.first().members)

        // Verify 20-row stats invariants
        assertEquals(20, result.statsRows.size)
        val map = result.statsRows.associate { it.label to it.count }
        assertEquals(map["الفريدة"], (map["المقبولون"] ?: 0) + (map["المستبعدون"] ?: 0))
        assertEquals(
            map["المقبولون"],
            (map["مرجعي فقط"] ?: 0) + (map["نمطي فقط"] ?: 0) + (map["مزدوج"] ?: 0)
        )
        assertEquals(
            map["المقبولون"],
            (map["المقبولون بحسب المجموعة ١"] ?: 0) +
                (map["المقبولون بحسب المجموعة ٢"] ?: 0) +
                (map["المقبولون بحسب المجموعة ٣"] ?: 0)
        )
    }

    @Test
    fun `numeric html entities and provenance records are accurately tracked`() {
        val html = """
            <p>&#48;1000012345</p>
            <p>No number here</p>
            <p><span>010</span>41234123</p>
        """.trimIndent()
        val trace = HtmlParagraphExtractor.extractFromHtml(html)
        assertEquals(3, trace.sourceParagraphCount)
        assertEquals(listOf("01000012345", "01041234123"), trace.uniqueNumbers)
        assertEquals(2, trace.matchedParagraphRecords.size)
        assertEquals(1, trace.matchedParagraphRecords[0].paragraphIndex)
        assertEquals(3, trace.matchedParagraphRecords[1].paragraphIndex)

        val pat1And7 = SpecAnalyzer.evaluateSingleNumber("01000012345")
        assertEquals(
            listOf(ClassificationRule.G2_4, ClassificationRule.G2_5),
            pat1And7.matchingRulesInPriorityOrder
        )
    }

    @Test
    fun `extraction catalog provides 46 distinct automatic methods and api discovery works`() {
        assertEquals(46, com.example.data.ExtractionMethod.entries.size)
        assertEquals(46, com.example.data.ExtractionMethod.entries.map { it.number }.distinct().size)

        val fetcher = com.example.data.PageFetcher()
        val sampleHtml = """
            <html>
              <body>
                <div>01011112222</div>
                <script src="/api/v1/numbers.json"></script>
                <script>fetch("https://eshop.vodafone.com.eg/api/red/numbers?page=1")</script>
              </body>
            </html>
        """.trimIndent()
        val apis = fetcher.discoverApiUrlsFromHtml("https://eshop.vodafone.com.eg/en/lines/red/numbers", sampleHtml)
        assertTrue(apis.any { it.contains("/api/v1/numbers.json") })
        assertTrue(apis.any { it.contains("/api/red/numbers") })

        val nodes = fetcher.extractAllTextNodesFromHtml(sampleHtml)
        assertEquals(listOf("01011112222"), nodes)

        val clean = fetcher.stripTrackingParams(
            "https://eshop.vodafone.com.eg/en/lines/red/numbers?channelId=REDPlanAR&c_id=DACS0335&c_source=Search"
        )
        assertEquals("https://eshop.vodafone.com.eg/en/lines/red/numbers?channelId=REDPlanAR", clean)

        val ar = fetcher.switchToArabicPortalUrl("https://eshop.vodafone.com.eg/en/lines/red/numbers")
        assertEquals("https://eshop.vodafone.com.eg/ar/lines/red/numbers", ar)
    }
}
