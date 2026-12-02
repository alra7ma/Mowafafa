package com.example.spec

enum class UnitCategory(val arabicLabel: String) {
    SPECIAL("خاص"),
    SINGLE("أحادي"),
    DOUBLE("ثنائي"),
    TRIPLE("ثلاثي"),
    QUAD("رباعي"),
    QUINT("خماسي"),
    SEXTUPLE("سداسي")
}

data class RefUnit(
    val value: String,
    val category: UnitCategory
)

data class Partition(
    val units: List<RefUnit>
) : Comparable<Partition> {
    val unitCount: Int get() = units.size

    fun formatted(): String = units.joinToString(" + ") { it.value }

    override fun compareTo(other: Partition): Int {
        val countCmp = this.unitCount.compareTo(other.unitCount)
        if (countCmp != 0) return countCmp
        for (i in units.indices) {
            val termCmp = this.units[i].value.compareTo(other.units[i].value)
            if (termCmp != 0) return termCmp
        }
        return 0
    }
}

enum class PatternType(val id: Int, val displayLabel: String, val statRowLabel: String) {
    PATTERN_1(1, "النمط 1: 010000ABCDE", "المقبولون بحسب النمط 010000ABCDE"),
    PATTERN_2(2, "النمط 2: 010ABCDABCD", "المقبولون بحسب النمط 010ABCDABCD"),
    PATTERN_3(3, "النمط 3: 010ABABCDCD", "المقبولون بحسب النمط 010ABABCDCD"),
    PATTERN_4(4, "النمط 4: 010AABBCCDD", "المقبولون بحسب النمط 010AABBCCDD"),
    PATTERN_5(5, "النمط 5: 010ABCDDCBA", "المقبولون بحسب النمط 010ABCDDCBA"),
    PATTERN_6(6, "النمط 6: 010ABCBA010", "المقبولون بحسب النمط 010ABCBA010"),
    PATTERN_7(7, "النمط 7: نهاية تصاعدية", "المقبولون بحسب النمط نهاية تصاعدية")
}

enum class AcceptancePath(val arabicLabel: String) {
    REFERENCE_ONLY("مرجعي فقط"),
    PATTERN_ONLY("نمطي فقط"),
    DUAL("مزدوج"),
    EXCLUDED("مستبعد")
}

enum class ClassificationGroup(val order: Int, val arabicTitle: String) {
    GROUP_1(1, "المجموعة الأولى"),
    GROUP_2(2, "المجموعة الثانية"),
    GROUP_3(3, "المجموعة الثالثة")
}

enum class ClassificationRule(
    val group: ClassificationGroup,
    val itemNumber: Int,
    val arabicTitle: String
) {
    G1_1(ClassificationGroup.GROUP_1, 1, "P₃(S) ≠ ∅"),
    G1_2(ClassificationGroup.GROUP_1, 2, "P₄(S) ≠ ∅"),
    G1_3(ClassificationGroup.GROUP_1, 3, "النمط 4: 010AABBCCDD"),
    G1_4(ClassificationGroup.GROUP_1, 4, "تقسيم من 5 وحدات فيه وحدة خماسية"),
    G1_5(ClassificationGroup.GROUP_1, 5, "تقسيم من 5 وحدات فيه وحدتان ثلاثيتان متجاورتان"),
    G1_6(ClassificationGroup.GROUP_1, 6, "تقسيم من 5 وحدات وحدته الأخيرة رباعية"),

    G2_1(ClassificationGroup.GROUP_2, 1, "تقسيم من 5 وحدات فيه وحدة رباعية"),
    G2_2(ClassificationGroup.GROUP_2, 2, "تقسيم من 5 وحدات فيه وحدتان ثلاثيتان غير متجاورتين"),
    G2_3(ClassificationGroup.GROUP_2, 3, "بقية من لهم P₅(S) ≠ ∅"),
    G2_4(ClassificationGroup.GROUP_2, 4, "النمط 7 (نهاية تصاعدية)"),
    G2_5(ClassificationGroup.GROUP_2, 5, "النمط 1: 010000ABCDE"),

    G3_1(ClassificationGroup.GROUP_3, 1, "النمط 3: 010ABABCDCD"),
    G3_2(ClassificationGroup.GROUP_3, 2, "النمط 2: 010ABCDABCD"),
    G3_3(ClassificationGroup.GROUP_3, 3, "النمط 6: 010ABCBA010"),
    G3_4(ClassificationGroup.GROUP_3, 4, "النمط 5: 010ABCDDCBA")
}

data class NumberEvaluation(
    val number: String,
    val firstAppearanceIndex: Int,
    val occurrenceCount: Int,
    val p3: List<Partition>,
    val p4: List<Partition>,
    val p5: List<Partition>,
    val matchedPatterns: Set<PatternType>,
    val acceptancePath: AcceptancePath,
    val classificationRule: ClassificationRule?,
    val matchingRulesInPriorityOrder: List<ClassificationRule> = listOfNotNull(classificationRule)
) {
    val isAccepted: Boolean get() = acceptancePath != AcceptancePath.EXCLUDED
    val allPartitions: List<Partition> get() = p3 + p4 + p5
    val totalPartitionsCount: Int get() = p3.size + p4.size + p5.size
    val auxiliaryNumericValue: Long get() = number.toLong()
}

enum class Group4RelationType(val order: Int, val arabicLabel: String) {
    CHAIN_DIFF_1(1, "سلسلة بفارق ١"),
    PAIR_DIFF_1(2, "زوج بفارق ١"),
    RELATION_DIFF_10(3, "مجموعة بفارق ١٠")
}

data class Group4Relation(
    val type: Group4RelationType,
    val members: List<String>,
    val consecutiveDiffs: List<Long>
) {
    val firstMemberValue: Long get() = members.first().toLong()
}

data class StatRow(
    val label: String,
    val count: Int
)

data class ParagraphMatchRecord(
    val paragraphIndex: Int,
    val paragraphText: String,
    val extractedNumbers: List<String>
)

data class ExtractionTrace(
    val sourceParagraphCount: Int,
    val rawOccurrences: List<String>,
    val uniqueNumbers: List<String>,
    val matchedParagraphRecords: List<ParagraphMatchRecord> = emptyList()
)

data class SpecAnalysisResult(
    val sourceDescription: String,
    val extractionTrace: ExtractionTrace,
    val evaluations: List<NumberEvaluation>,
    val acceptedNumbers: List<NumberEvaluation>,
    val excludedNumbers: List<NumberEvaluation>,
    val group4Relations: List<Group4Relation>,
    val statsRows: List<StatRow>,
    val totalAcceptedPartitions: Int,
    val markdownReport: String,
    val finalSummaryLine: String
)
