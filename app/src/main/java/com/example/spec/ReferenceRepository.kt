package com.example.spec

/**
 * المستودع المرجعي R — 98 وحدة لا غير (القسم 3).
 * ملاحظة: الفئة هي القسم المذكور لا الطول؛
 * «010» و«0100» و«01000» وحدات خاصة مستقلة، فليست ثلاثية ولا رباعية ولا خماسية.
 */
object ReferenceRepository {

    private val special = listOf("010", "0100", "01000")
        .map { RefUnit(it, UnitCategory.SPECIAL) }

    private val single = listOf("9", "8", "7", "6", "5", "4", "3", "2", "1", "0")
        .map { RefUnit(it, UnitCategory.SINGLE) }

    private val double = listOf(
        "00", "99", "90", "88", "80", "77", "70", "66", "60",
        "55", "50", "44", "40", "33", "30", "22", "20", "19",
        "18", "17", "16", "15", "14", "13", "12", "11", "10"
    ).map { RefUnit(it, UnitCategory.DOUBLE) }

    private val triple = listOf(
        "000", "999", "900", "888", "800", "777", "700", "666", "600",
        "555", "500", "444", "400", "333", "300", "222", "200", "111", "100"
    ).map { RefUnit(it, UnitCategory.TRIPLE) }

    private val quad = listOf(
        "8000", "7777", "7000", "6666", "6000", "5555", "5000", "4444", "4000",
        "3333", "3000", "2222", "2000", "1111", "1000", "0000", "9999", "9000", "8888"
    ).map { RefUnit(it, UnitCategory.QUAD) }

    private val quint = listOf(
        "99999", "88888", "77777", "66666", "55555",
        "44444", "33333", "22222", "11111", "00000"
    ).map { RefUnit(it, UnitCategory.QUINT) }

    private val sextuple = listOf(
        "999999", "888888", "777777", "666666", "555555",
        "444444", "333333", "222222", "111111", "000000"
    ).map { RefUnit(it, UnitCategory.SEXTUPLE) }

    val allUnits: List<RefUnit> = special + single + double + triple + quad + quint + sextuple

    val unitMap: Map<String, RefUnit> = allUnits.associateBy { it.value }

    init {
        require(allUnits.size == 98) { "ReferenceRepository must contain exactly 98 units." }
        require(unitMap.size == 98) { "ReferenceRepository units must be unique." }
    }
}
