package com.wodgen.ultimate.engine

import com.wodgen.ultimate.data.PercentageRow
import com.wodgen.ultimate.data.PlateBreakdown
import com.wodgen.ultimate.data.PlateCount
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object Calculator {
    private const val KG_PER_LB = 0.45359237
    const val MAX_WEIGHT_INPUT = 5000.0
    const val MAX_REPS_INPUT = 100.0

    /**
     * Parses localized decimals including thousands separators ("1,234.5", "1.234,5", "1 234,5", "102,5").
     */
    fun parseDecimal(raw: String): Double? {
        val compact = raw.trim().replace(" ", "").replace("\u00A0", "")
        if (compact.isEmpty()) return null
        val lastComma = compact.lastIndexOf(',')
        val lastDot = compact.lastIndexOf('.')
        val normalized = when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    compact.replace(".", "").replace(',', '.')
                } else {
                    compact.replace(",", "")
                }
            }
            lastComma >= 0 -> compact.replace(',', '.')
            else -> compact
        }
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun calculateOneRepMax(weight: Double, reps: Double): Int {
        if (!weight.isFinite() || !reps.isFinite() || weight <= 0.0 || reps < 1.0) return 0
        if (weight > MAX_WEIGHT_INPUT || reps > MAX_REPS_INPUT) return 0
        val estimate = if (reps == 1.0) weight else weight * (1.0 + reps / 30.0)
        return estimate.roundToInt()
    }

    fun calculatePercentages(oneRepMax: Int): List<PercentageRow> {
        if (oneRepMax <= 0) return emptyList()
        return listOf(100, 95, 90, 85, 80, 75, 70, 65, 60, 55, 50).map { p ->
            PercentageRow(percentage = p, value = (oneRepMax * (p / 100.0)).roundToInt())
        }
    }

    fun convertWeight(value: Double, fromUnit: String, toUnit: String): Double {
        if (!value.isFinite() || value <= 0.0) return 0.0
        val raw = when {
            fromUnit == toUnit -> value
            fromUnit == "kg" && toUnit == "lbs" -> value / KG_PER_LB
            fromUnit == "lbs" && toUnit == "kg" -> value * KG_PER_LB
            else -> value
        }
        return (raw * 10.0).roundToLong() / 10.0
    }

    fun calculateBarbellPlates(
        targetWeight: Double,
        unit: String = "kg",
        customBarWeight: Double? = null
    ): PlateBreakdown {
        val defaultBar = if (unit == "lbs") 45.0 else 20.0
        val barWeight = customBarWeight?.takeIf { it.isFinite() && it > 0.0 } ?: defaultBar
        val availablePlates = if (unit == "lbs") {
            listOf(45.0, 35.0, 25.0, 15.0, 10.0, 5.0, 2.5)
        } else {
            listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 1.25)
        }

        if (!targetWeight.isFinite() || targetWeight <= barWeight) {
            return PlateBreakdown(
                barWeight = barWeight,
                perSide = emptyList(),
                remainder = 0.0,
                totalLoaded = maxOf(0.0, barWeight)
            )
        }

        var remainingPerSide = (targetWeight - barWeight) / 2.0
        val perSide = mutableListOf<PlateCount>()

        for (plate in availablePlates) {
            val count = floor((remainingPerSide + 1e-6) / plate).toInt()
            if (count > 0) {
                perSide.add(PlateCount(weight = plate, count = count))
                remainingPerSide = maxOf(0.0, ((remainingPerSide - count * plate) * 100.0).roundToLong() / 100.0)
            }
        }

        val loadedPlates = perSide.sumOf { it.weight * it.count }
        val totalLoaded = ((barWeight + loadedPlates * 2.0) * 100.0).roundToLong() / 100.0
        val remainder = maxOf(0.0, ((targetWeight - totalLoaded) * 100.0).roundToLong() / 100.0)
        return PlateBreakdown(
            barWeight = barWeight,
            perSide = perSide,
            remainder = remainder,
            totalLoaded = totalLoaded
        )
    }

    fun formatPlateWeight(value: Double): String {
        if (!value.isFinite()) return "0"
        val rounded = (value * 100.0).roundToLong() / 100.0
        val normalized = if (rounded == 0.0) 0.0 else rounded
        return if (normalized % 1.0 == 0.0) {
            normalized.toInt().toString()
        } else {
            normalized.toString().trimEnd('0').trimEnd('.')
        }
    }
}
