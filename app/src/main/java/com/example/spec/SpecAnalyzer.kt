package com.example.spec

/**
 * محرك التنفيذ الإلزامي للمواصفة الفنية (الأقسام 4–11).
 */
object SpecAnalyzer {

    private val ascending4Suffixes = setOf(
        "0123", "1234", "2345", "3456", "4567", "5678", "6789"
    )
    private val ascending5Suffixes = setOf(
        "01234", "12345", "23456", "34567", "45678", "56789"
    )

    fun analyze(
        extractionTrace: ExtractionTrace,
        sourceDescription: String
    ): SpecAnalysisResult {
        val rawCounts = extractionTrace.rawOccurrences.groupingBy { it }.eachCount()

        // Step 1-4: Evaluate every unique number completely across both paths
        val evaluations = extractionTrace.uniqueNumbers.mapIndexed { index, number ->
            evaluateSingleNumber(
                number = number,
                firstAppearanceIndex = index,
                occurrenceCount = rawCounts[number] ?: 1
            )
        }

        val acceptedNumbers = evaluations.filter { it.isAccepted }
        val excludedNumbers = evaluations.filterNot { it.isAccepted }

        // Group 4: Relational analysis on accepted unique numbers
        val group4Relations = computeGroup4Relations(acceptedNumbers)

        // Statistics (20 rows in exact literal order)
        val statsRows = buildStatsRows(
            rawOccurrencesCount = extractionTrace.rawOccurrences.size,
            uniqueCount = evaluations.size,
            acceptedNumbers = acceptedNumbers,
            excludedCount = excludedNumbers.size,
            group4Relations = group4Relations
        )

        val totalAcceptedPartitions = acceptedNumbers.sumOf { it.totalPartitionsCount }

        val finalSummaryLine = buildFinalSummaryLine(
            uniqueCount = evaluations.size,
            acceptedNumbers = acceptedNumbers,
            totalAcceptedPartitions = totalAcceptedPartitions,
            group4Count = group4Relations.size
        )

        val markdownReport = SpecReportFormatter.formatFullReport(
            statsRows = statsRows,
            acceptedNumbers = acceptedNumbers,
            group4Relations = group4Relations,
            finalSummaryLine = finalSummaryLine
        )

        return SpecAnalysisResult(
            sourceDescription = sourceDescription,
            extractionTrace = extractionTrace,
            evaluations = evaluations,
            acceptedNumbers = acceptedNumbers,
            excludedNumbers = excludedNumbers,
            group4Relations = group4Relations,
            statsRows = statsRows,
            totalAcceptedPartitions = totalAcceptedPartitions,
            markdownReport = markdownReport,
            finalSummaryLine = finalSummaryLine
        )
    }

    fun evaluateSingleNumber(
        number: String,
        firstAppearanceIndex: Int = 0,
        occurrenceCount: Int = 1
    ): NumberEvaluation {
        require(number.length == 11 && number.startsWith("010") && number.all { it.isDigit() }) {
            "Number must be exactly 11 digits starting with 010: $number"
        }

        val allPartitions = findAllPartitions(number)
        val p3 = allPartitions.filter { it.unitCount == 3 }.sorted()
        val p4 = allPartitions.filter { it.unitCount == 4 }.sorted()
        val p5 = allPartitions.filter { it.unitCount == 5 }.sorted()

        val refAccept = p3.isNotEmpty() || p4.isNotEmpty() || p5.isNotEmpty()
        val matchedPatterns = evaluatePatterns(number)
        val patternAccept = matchedPatterns.isNotEmpty()

        val acceptancePath = when {
            refAccept && patternAccept -> AcceptancePath.DUAL
            refAccept -> AcceptancePath.REFERENCE_ONLY
            patternAccept -> AcceptancePath.PATTERN_ONLY
            else -> AcceptancePath.EXCLUDED
        }

        val matchingRules = if (acceptancePath != AcceptancePath.EXCLUDED) {
            findMatchingRulesInPriorityOrder(p3, p4, p5, matchedPatterns)
        } else {
            emptyList()
        }

        return NumberEvaluation(
            number = number,
            firstAppearanceIndex = firstAppearanceIndex,
            occurrenceCount = occurrenceCount,
            p3 = p3,
            p4 = p4,
            p5 = p5,
            matchedPatterns = matchedPatterns,
            acceptancePath = acceptancePath,
            classificationRule = matchingRules.firstOrNull(),
            matchingRulesInPriorityOrder = matchingRules
        )
    }

    fun findAllPartitions(s: String): List<Partition> {
        val results = mutableListOf<Partition>()
        val current = mutableListOf<RefUnit>()

        fun dfs(pos: Int) {
            if (pos == s.length) {
                if (current.size in 3..5) {
                    results.add(Partition(current.toList()))
                }
                return
            }
            if (current.size >= 5) return

            val maxLen = minOf(6, s.length - pos)
            for (len in 1..maxLen) {
                val sub = s.substring(pos, pos + len)
                val unit = ReferenceRepository.unitMap[sub] ?: continue
                current.add(unit)
                dfs(pos + len)
                current.removeAt(current.lastIndex)
            }
        }

        dfs(0)
        return results
    }

    fun evaluatePatterns(s: String): Set<PatternType> {
        val matched = linkedSetOf<PatternType>()

        // 1. "010000ABCDE"
        if (s.startsWith("010000")) {
            matched.add(PatternType.PATTERN_1)
        }
        // 2. "010ABCDABCD"
        if (s.substring(3, 7) == s.substring(7, 11)) {
            matched.add(PatternType.PATTERN_2)
        }
        // 3. "010ABABCDCD"
        if (s.substring(3, 5) == s.substring(5, 7) && s.substring(7, 9) == s.substring(9, 11)) {
            matched.add(PatternType.PATTERN_3)
        }
        // 4. "010AABBCCDD"
        if (s[3] == s[4] && s[5] == s[6] && s[7] == s[8] && s[9] == s[10]) {
            matched.add(PatternType.PATTERN_4)
        }
        // 5. "010ABCDDCBA"
        if (s[3] == s[10] && s[4] == s[9] && s[5] == s[8] && s[6] == s[7]) {
            matched.add(PatternType.PATTERN_5)
        }
        // 6. "010ABCBA010"
        if (s.endsWith("010") && s[3] == s[7] && s[4] == s[6]) {
            matched.add(PatternType.PATTERN_6)
        }
        // 7. Ascending ending (last 4 or last 5 digits)
        if (s.substring(7, 11) in ascending4Suffixes || s.substring(6, 11) in ascending5Suffixes) {
            matched.add(PatternType.PATTERN_7)
        }

        return matched
    }

    private fun findMatchingRulesInPriorityOrder(
        p3: List<Partition>,
        p4: List<Partition>,
        p5: List<Partition>,
        matchedPatterns: Set<PatternType>
    ): List<ClassificationRule> {
        val rules = mutableListOf<ClassificationRule>()

        // Group 1
        if (p3.isNotEmpty()) rules.add(ClassificationRule.G1_1)
        if (p4.isNotEmpty()) rules.add(ClassificationRule.G1_2)
        if (PatternType.PATTERN_4 in matchedPatterns) rules.add(ClassificationRule.G1_3)
        if (p5.any { p -> p.units.any { it.category == UnitCategory.QUINT } }) {
            rules.add(ClassificationRule.G1_4)
        }
        if (p5.any { p -> hasAdjacentTriples(p) }) {
            rules.add(ClassificationRule.G1_5)
        }
        if (p5.any { p -> p.units.last().category == UnitCategory.QUAD }) {
            rules.add(ClassificationRule.G1_6)
        }

        // Group 2
        if (p5.any { p -> p.units.any { it.category == UnitCategory.QUAD } }) {
            rules.add(ClassificationRule.G2_1)
        }
        if (p5.any { p -> hasNonAdjacentTriples(p) }) {
            rules.add(ClassificationRule.G2_2)
        }
        if (p5.isNotEmpty()) rules.add(ClassificationRule.G2_3)
        if (PatternType.PATTERN_7 in matchedPatterns) rules.add(ClassificationRule.G2_4)
        if (PatternType.PATTERN_1 in matchedPatterns) rules.add(ClassificationRule.G2_5)

        // Group 3
        if (PatternType.PATTERN_3 in matchedPatterns) rules.add(ClassificationRule.G3_1)
        if (PatternType.PATTERN_2 in matchedPatterns) rules.add(ClassificationRule.G3_2)
        if (PatternType.PATTERN_6 in matchedPatterns) rules.add(ClassificationRule.G3_3)
        if (PatternType.PATTERN_5 in matchedPatterns) rules.add(ClassificationRule.G3_4)

        require(rules.isNotEmpty()) { "Accepted number did not match any classification rule." }
        return rules
    }

    private fun hasAdjacentTriples(partition: Partition): Boolean {
        val u = partition.units
        for (i in 0 until u.lastIndex) {
            if (u[i].category == UnitCategory.TRIPLE && u[i + 1].category == UnitCategory.TRIPLE) {
                return true
            }
        }
        return false
    }

    private fun hasNonAdjacentTriples(partition: Partition): Boolean {
        val u = partition.units
        for (i in u.indices) {
            if (u[i].category != UnitCategory.TRIPLE) continue
            for (j in (i + 2) until u.size) {
                if (u[j].category == UnitCategory.TRIPLE) {
                    return true
                }
            }
        }
        return false
    }

    private fun computeGroup4Relations(acceptedNumbers: List<NumberEvaluation>): List<Group4Relation> {
        if (acceptedNumbers.isEmpty()) return emptyList()

        val valueToString = acceptedNumbers.associate { it.auxiliaryNumericValue to it.number }
        val sortedValues = valueToString.keys.sorted()
        val valueSet = sortedValues.toHashSet()

        val relations = mutableListOf<Group4Relation>()

        // 1. Maximal chains with difference 1 (k >= 3)
        for (v in sortedValues) {
            if ((v - 1L) !in valueSet) {
                val members = mutableListOf(valueToString.getValue(v))
                var cur = v
                while ((cur + 1L) in valueSet) {
                    cur += 1L
                    members.add(valueToString.getValue(cur))
                }
                if (members.size >= 3) {
                    relations.add(
                        Group4Relation(
                            type = Group4RelationType.CHAIN_DIFF_1,
                            members = members,
                            consecutiveDiffs = List(members.size - 1) { 1L }
                        )
                    )
                }
            }
        }

        // 2. All pairs with difference 1 (including those inside chains)
        for (v in sortedValues) {
            if ((v + 1L) in valueSet) {
                relations.add(
                    Group4Relation(
                        type = Group4RelationType.PAIR_DIFF_1,
                        members = listOf(valueToString.getValue(v), valueToString.getValue(v + 1L)),
                        consecutiveDiffs = listOf(1L)
                    )
                )
            }
        }

        // 3. Maximal progressions with difference 10 (k >= 2)
        for (v in sortedValues) {
            if ((v - 10L) !in valueSet && (v + 10L) in valueSet) {
                val members = mutableListOf(valueToString.getValue(v))
                var cur = v
                while ((cur + 10L) in valueSet) {
                    cur += 10L
                    members.add(valueToString.getValue(cur))
                }
                if (members.size >= 2) {
                    relations.add(
                        Group4Relation(
                            type = Group4RelationType.RELATION_DIFF_10,
                            members = members,
                            consecutiveDiffs = List(members.size - 1) { 10L }
                        )
                    )
                }
            }
        }

        return relations.sortedWith(
            compareBy<Group4Relation> { it.type.order }.thenBy { it.firstMemberValue }
        )
    }

    private fun buildStatsRows(
        rawOccurrencesCount: Int,
        uniqueCount: Int,
        acceptedNumbers: List<NumberEvaluation>,
        excludedCount: Int,
        group4Relations: List<Group4Relation>
    ): List<StatRow> {
        val refOnlyCount = acceptedNumbers.count { it.acceptancePath == AcceptancePath.REFERENCE_ONLY }
        val patternOnlyCount = acceptedNumbers.count { it.acceptancePath == AcceptancePath.PATTERN_ONLY }
        val dualCount = acceptedNumbers.count { it.acceptancePath == AcceptancePath.DUAL }

        val g1Count = acceptedNumbers.count { it.classificationRule?.group == ClassificationGroup.GROUP_1 }
        val g2Count = acceptedNumbers.count { it.classificationRule?.group == ClassificationGroup.GROUP_2 }
        val g3Count = acceptedNumbers.count { it.classificationRule?.group == ClassificationGroup.GROUP_3 }

        val p4Count = acceptedNumbers.count { PatternType.PATTERN_4 in it.matchedPatterns }
        val p2Count = acceptedNumbers.count { PatternType.PATTERN_2 in it.matchedPatterns }
        val p3Count = acceptedNumbers.count { PatternType.PATTERN_3 in it.matchedPatterns }
        val p6Count = acceptedNumbers.count { PatternType.PATTERN_6 in it.matchedPatterns }
        val p5Count = acceptedNumbers.count { PatternType.PATTERN_5 in it.matchedPatterns }
        val p1Count = acceptedNumbers.count { PatternType.PATTERN_1 in it.matchedPatterns }
        val p7Count = acceptedNumbers.count { PatternType.PATTERN_7 in it.matchedPatterns }

        val chain1Count = group4Relations.count { it.type == Group4RelationType.CHAIN_DIFF_1 }
        val pair1Count = group4Relations.count { it.type == Group4RelationType.PAIR_DIFF_1 }
        val rel10Count = group4Relations.count { it.type == Group4RelationType.RELATION_DIFF_10 }

        return listOf(
            StatRow("الظهورات الخام", rawOccurrencesCount),
            StatRow("الفريدة", uniqueCount),
            StatRow("المقبولون", acceptedNumbers.size),
            StatRow("المستبعدون", excludedCount),
            StatRow("مرجعي فقط", refOnlyCount),
            StatRow("نمطي فقط", patternOnlyCount),
            StatRow("مزدوج", dualCount),
            StatRow("المقبولون بحسب المجموعة ١", g1Count),
            StatRow("المقبولون بحسب المجموعة ٢", g2Count),
            StatRow("المقبولون بحسب المجموعة ٣", g3Count),
            StatRow("المقبولون بحسب النمط 010AABBCCDD", p4Count),
            StatRow("المقبولون بحسب النمط 010ABCDABCD", p2Count),
            StatRow("المقبولون بحسب النمط 010ABABCDCD", p3Count),
            StatRow("المقبولون بحسب النمط 010ABCBA010", p6Count),
            StatRow("المقبولون بحسب النمط 010ABCDDCBA", p5Count),
            StatRow("المقبولون بحسب النمط 010000ABCDE", p1Count),
            StatRow("المقبولون بحسب النمط نهاية تصاعدية", p7Count),
            StatRow("سلسلة بفارق ١", chain1Count),
            StatRow("زوج بفارق ١", pair1Count),
            StatRow("مجموعة بفارق ١٠", rel10Count)
        )
    }

    private fun buildFinalSummaryLine(
        uniqueCount: Int,
        acceptedNumbers: List<NumberEvaluation>,
        totalAcceptedPartitions: Int,
        group4Count: Int
    ): String {
        val refOnly = acceptedNumbers.count { it.acceptancePath == AcceptancePath.REFERENCE_ONLY }
        val patOnly = acceptedNumbers.count { it.acceptancePath == AcceptancePath.PATTERN_ONLY }
        val dual = acceptedNumbers.count { it.acceptancePath == AcceptancePath.DUAL }
        return "النتيجة النهائية: الأرقام الفريدة $uniqueCount، والمقبولة ${acceptedNumbers.size} " +
            "(مرجعي فقط: $refOnly، نمطي فقط: $patOnly، مزدوج: $dual)، " +
            "بإجمالي $totalAcceptedPartitions تقسيمًا مرجعيًا صحيحًا، و$group4Count علاقة في المجموعة 4."
    }
}
