package com.cairocoder.mikrotekmanager.data

import com.cairocoder.mikrotekmanager.model.DeviceCategoryBreakdown

/**
 * Reconciles the deep analytics sheet with the per-device total shown on the Analytics list card.
 *
 * The list card total comes from the router usage ledger (Simple Queue counters, daily deltas).
 * The deep sheet categories come from Traffic Flow sessions, which can cover only part of the
 * traffic (for example FastTracked connections, or hours before flow export was active).
 * The sheet headline therefore uses the ledger total, and whatever the ledger counted but deep
 * analysis did not classify is shown as an explicit remainder so the numbers add up.
 */
data class DeepUsageReconciliation(
    val totalBytes: Long,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val classifiedBytes: Long,
    val classifiedDownloadBytes: Long,
    val classifiedUploadBytes: Long,
    val unclassifiedBytes: Long,
    val unclassifiedDownloadBytes: Long,
    val unclassifiedUploadBytes: Long,
    val classifiedExceedsTotal: Boolean,
    val usesLedgerTotal: Boolean
) {
    val unclassifiedSharePercent: Float
        get() = if (totalBytes > 0L) (unclassifiedBytes.toDouble() * 100.0 / totalBytes.toDouble()).toFloat() else 0f

    val hasUnclassified: Boolean
        get() = unclassifiedBytes > 0L
}

object DeepUsageReconciler {

    /** Remainder smaller than this is treated as rounding noise and hidden. */
    const val MIN_REMAINDER_BYTES = 1024L

    fun reconcile(
        ledgerTotalBytes: Long?,
        ledgerDownloadBytes: Long?,
        ledgerUploadBytes: Long?,
        breakdown: DeviceCategoryBreakdown?
    ): DeepUsageReconciliation {
        val classifiedDown = breakdown?.categories?.sumOf { it.bytesDown.coerceAtLeast(0L) }
            ?: breakdown?.totalBytesDown?.coerceAtLeast(0L) ?: 0L
        val classifiedUp = breakdown?.categories?.sumOf { it.bytesUp.coerceAtLeast(0L) }
            ?: breakdown?.totalBytesUp?.coerceAtLeast(0L) ?: 0L
        val classified = classifiedDown + classifiedUp

        val ledgerTotal = ledgerTotalBytes?.coerceAtLeast(0L)
        val useLedger = ledgerTotal != null && ledgerTotal > 0L
        if (!useLedger) {
            val deepDown = breakdown?.totalBytesDown?.coerceAtLeast(0L) ?: classifiedDown
            val deepUp = breakdown?.totalBytesUp?.coerceAtLeast(0L) ?: classifiedUp
            return DeepUsageReconciliation(
                totalBytes = deepDown + deepUp,
                downloadBytes = deepDown,
                uploadBytes = deepUp,
                classifiedBytes = classified,
                classifiedDownloadBytes = classifiedDown,
                classifiedUploadBytes = classifiedUp,
                unclassifiedBytes = 0L,
                unclassifiedDownloadBytes = 0L,
                unclassifiedUploadBytes = 0L,
                classifiedExceedsTotal = false,
                usesLedgerTotal = false
            )
        }

        val total = ledgerTotal!!
        var down = ledgerDownloadBytes?.coerceAtLeast(0L) ?: 0L
        var up = ledgerUploadBytes?.coerceAtLeast(0L) ?: 0L
        if (down + up != total) {
            // Keep down + up consistent with the headline total.
            if (down + up == 0L) {
                down = total
                up = 0L
            } else {
                val scaledDown = (total.toDouble() * down.toDouble() / (down + up).toDouble()).toLong()
                down = scaledDown
                up = total - scaledDown
            }
        }

        val exceeds = classified > total + MIN_REMAINDER_BYTES
        val remainder = (total - classified).coerceAtLeast(0L)
        val showRemainder = !exceeds && remainder >= MIN_REMAINDER_BYTES
        val remDown = if (showRemainder) (down - classifiedDown).coerceAtLeast(0L) else 0L
        val remUp = if (showRemainder) (remainder - remDown).coerceAtLeast(0L) else 0L

        return DeepUsageReconciliation(
            totalBytes = total,
            downloadBytes = down,
            uploadBytes = up,
            classifiedBytes = classified,
            classifiedDownloadBytes = classifiedDown,
            classifiedUploadBytes = classifiedUp,
            unclassifiedBytes = if (showRemainder) remainder else 0L,
            unclassifiedDownloadBytes = remDown,
            unclassifiedUploadBytes = remUp,
            classifiedExceedsTotal = exceeds,
            usesLedgerTotal = true
        )
    }
}
