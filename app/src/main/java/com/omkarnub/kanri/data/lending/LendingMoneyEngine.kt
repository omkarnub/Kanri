package com.omkarnub.kanri.data.lending

import com.omkarnub.kanri.data.db.LendingEntity
import com.omkarnub.kanri.data.db.LendingRepaymentEntity
import com.omkarnub.kanri.util.MoneyMath
import kotlin.math.min

object LendingMoneyEngine {

    fun effectiveOriginal(entity: LendingEntity): Double =
        entity.originalAmount ?: entity.amount

    fun outstanding(entity: LendingEntity): Double =
        if (entity.isSettled) 0.0 else MoneyMath.roundTo2Decimals(entity.amount)

    fun canEditAmountOrType(repayments: List<LendingRepaymentEntity>): Boolean =
        repayments.isEmpty()

    /**
     * Executes repay(r) using exact integer-paise arithmetic.
     * Requires 0 < r <= outstanding.
     * If original_amount is null, sets it to current amount.
     * If r < amount: inserts repayment row, amount -= r.
     * If r == amount: inserts repayment row, is_settled = 1, amount unchanged.
     */
    fun applyRepayment(
        entity: LendingEntity,
        repaymentAmount: Double,
        paidAt: Long = System.currentTimeMillis(),
        note: String? = null
    ): Pair<LendingEntity, LendingRepaymentEntity> {
        val repayPaise = MoneyMath.toPaise(repaymentAmount)
        require(repayPaise > 0L) { "Repayment amount must be greater than zero ($repaymentAmount)" }
        val outstandingPaise = MoneyMath.toPaise(outstanding(entity))
        require(!entity.isSettled && outstandingPaise > 0L) { "Cannot repay an already settled entry" }
        require(repayPaise <= outstandingPaise) {
            "Repayment amount ($repaymentAmount) cannot exceed outstanding balance (${MoneyMath.fromPaise(outstandingPaise)})"
        }

        val original = entity.originalAmount ?: entity.amount
        val cleanRepayment = MoneyMath.fromPaise(repayPaise)
        val repayment = LendingRepaymentEntity(
            lendingId = entity.id,
            amount = cleanRepayment,
            paidAt = paidAt,
            note = note
        )

        val isExact = repayPaise >= outstandingPaise
        val updated = if (isExact) {
            entity.copy(
                originalAmount = original,
                amount = entity.amount, // amount unchanged
                isSettled = true
            )
        } else {
            val remainingPaise = (outstandingPaise - repayPaise).coerceAtLeast(0L)
            entity.copy(
                originalAmount = original,
                amount = MoneyMath.fromPaise(remainingPaise),
                isSettled = false
            )
        }
        return Pair(updated, repayment)
    }

    /**
     * Executes settleAll(entry) == repay(outstanding).
     */
    fun applySettleAll(
        entity: LendingEntity,
        paidAt: Long = System.currentTimeMillis(),
        note: String? = null
    ): Pair<LendingEntity, LendingRepaymentEntity> {
        val currentOutstanding = outstanding(entity)
        return applyRepayment(entity, currentOutstanding, paidAt, note)
    }

    /**
     * Executes undoLastRepayment(entry, repayments) using exact integer-paise arithmetic.
     * Works on the latest repayment only.
     * If entry is settled: is_settled = 0, amount unchanged.
     * Otherwise: amount += r.
     */
    fun applyUndoLastRepayment(
        entity: LendingEntity,
        repayments: List<LendingRepaymentEntity>
    ): Pair<LendingEntity, LendingRepaymentEntity> {
        require(repayments.isNotEmpty()) { "No repayments to undo" }
        val latest = repayments.sortedWith(
            compareByDescending<LendingRepaymentEntity> { it.paidAt }.thenByDescending { it.id }
        ).first()

        val updated = if (entity.isSettled) {
            entity.copy(
                isSettled = false // amount left unchanged
            )
        } else {
            entity.copy(
                amount = MoneyMath.add(entity.amount, latest.amount)
            )
        }
        return Pair(updated, latest)
    }

    /**
     * Reopening a legacy settled entry (no repayment rows) just flips is_settled = 0.
     */
    fun applyReopenLegacy(
        entity: LendingEntity,
        repayments: List<LendingRepaymentEntity>
    ): LendingEntity {
        require(repayments.isEmpty()) { "Cannot reopen legacy settled entry when repayment rows exist; undo repayment instead" }
        require(entity.isSettled) { "Entry is not settled" }
        return entity.copy(isSettled = false)
    }

    /**
     * Person-level repayment allocates oldest-first (by date ASC, id ASC)
     * across that person's open entries of the chosen direction, capped at total outstanding.
     */
    fun allocatePersonRepayment(
        openEntries: List<LendingEntity>,
        repaymentAmount: Double,
        paidAt: Long = System.currentTimeMillis(),
        note: String? = null
    ): List<Pair<LendingEntity, LendingRepaymentEntity>> {
        val repayPaise = MoneyMath.toPaise(repaymentAmount)
        require(repayPaise > 0L) { "Repayment amount must be positive" }
        val sorted = openEntries.sortedWith(compareBy<LendingEntity> { it.date }.thenBy { it.id })
        var totalOutstandingPaise = 0L
        for (entry in sorted) {
            totalOutstandingPaise += MoneyMath.toPaise(outstanding(entry))
        }
        var remainingPaise = min(repayPaise, totalOutstandingPaise)
        val results = mutableListOf<Pair<LendingEntity, LendingRepaymentEntity>>()

        for (entry in sorted) {
            if (remainingPaise <= 0L) break
            val outPaise = MoneyMath.toPaise(outstanding(entry))
            if (outPaise <= 0L) continue
            val chunkPaise = min(remainingPaise, outPaise)
            val result = applyRepayment(entry, MoneyMath.fromPaise(chunkPaise), paidAt, note)
            results.add(result)
            remainingPaise -= chunkPaise
        }
        return results
    }
}
