package com.example.spec

/**
 * القسم 9 والقسم 10: تنسيق المخرجات النصية وجدول الإحصاءات حرفيًا وفق المواصفة.
 */
object SpecReportFormatter {

    fun formatFullReport(
        statsRows: List<StatRow>,
        acceptedNumbers: List<NumberEvaluation>,
        group4Relations: List<Group4Relation>,
        finalSummaryLine: String
    ): String = buildString {
        // 1. الأرقام المستخرجة والمقبولة والنتائج النهائية (جدول واحد مدمج من 20 صفًا)
        appendLine("### الأرقام المستخرجة والمقبولة والنتائج النهائية")
        appendLine()
        appendLine("| البند | العدد |")
        appendLine("| :--- | ---: |")
        for (row in statsRows) {
            appendLine("| ${row.label} | ${row.count} |")
        }
        appendLine()

        // 2. سجل الأرقام المقبولة
        appendLine("### سجل الأرقام المقبولة")
        appendLine()
        if (acceptedNumbers.isEmpty()) {
            appendLine("لا توجد أرقام مقبولة.")
            appendLine()
        } else {
            val groupedByGroup = acceptedNumbers
                .groupBy { it.classificationRule!!.group }
                .toSortedMap(compareBy { it.order })

            for ((group, groupMembers) in groupedByGroup) {
                appendLine("#### ${group.arabicTitle}")
                appendLine()

                val byRule = groupMembers
                    .groupBy { it.classificationRule!! }
                    .toSortedMap(compareBy { it.itemNumber })

                for ((rule, ruleMembers) in byRule) {
                    val orderedMembers = ruleMembers.sortedBy { it.firstAppearanceIndex }
                    appendLine("**${rule.group.order}.${rule.itemNumber} ${rule.arabicTitle}** — عدد الأرقام: ${orderedMembers.size}")
                    appendLine()
                    var rulePartitionSum = 0
                    for (eval in orderedMembers) {
                        appendLine("- `${eval.number}` (${eval.acceptancePath.arabicLabel})")
                        val partitions = eval.allPartitions
                        rulePartitionSum += partitions.size
                        for (partition in partitions) {
                            appendLine("  - ${partition.formatted()}")
                        }
                    }
                    if (rulePartitionSum > 0) {
                        appendLine()
                        appendLine("إجمالي البند: ${orderedMembers.size} رقمًا، وعدد تقسيماتها المرجعية الصحيحة: $rulePartitionSum")
                    }
                    appendLine()
                }
            }
        }

        // 3. المجموعة الرابعة وتقسيماتها
        appendLine("### المجموعة الرابعة وتقسيماتها")
        appendLine()
        for (type in Group4RelationType.entries.sortedBy { it.order }) {
            val ofType = group4Relations
                .filter { it.type == type }
                .sortedBy { it.firstMemberValue }
            appendLine("#### ${type.arabicLabel}")
            if (ofType.isEmpty()) {
                appendLine("لا يوجد")
            } else {
                for (rel in ofType) {
                    val membersJoined = rel.members.joinToString(" — ")
                    val diffsJoined = rel.consecutiveDiffs.joinToString("، ")
                    appendLine("- ${rel.type.arabicLabel} (${rel.members.size} أرقام): $membersJoined | الفوارق: [$diffsJoined]")
                }
            }
            appendLine()
        }

        // 4. النتيجة النهائية (سطر واحد)
        append(finalSummaryLine)
    }
}
