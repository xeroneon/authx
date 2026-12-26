package dev.xeroneon.authx.autofill

import android.content.Context
import android.service.autofill.Dataset
import android.service.autofill.FillResponse
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import dev.xeroneon.authx.R
import dev.xeroneon.authx.core.CodeFormat
import dev.xeroneon.authx.core.OtpFieldMatcher
import dev.xeroneon.authx.core.VaultAccount
import dev.xeroneon.authx.core.sortAccounts

/** Builds AutofillService FillResponses (one dataset per account) with RemoteViews rows. */
object AutofillResponses {

    private const val MAX_DATASETS = 20

    fun build(
        context: Context,
        accounts: List<VaultAccount>,
        targetIds: List<AutofillId>,
        appLabel: String?,
        nowEpochSeconds: Long = System.currentTimeMillis() / 1000L,
    ): FillResponse? {
        if (targetIds.isEmpty() || accounts.isEmpty()) return null
        val ranked = OtpFieldMatcher.rankAccountsForApp(sortAccounts(accounts), appLabel)
        val builder = FillResponse.Builder()
        var added = 0
        for (account in ranked) {
            val code = runCatching { account.codeAt(nowEpochSeconds) }.getOrNull() ?: continue
            if (code.length < 6) continue
            val remoteViews = RemoteViews(context.packageName, R.layout.autofill_dataset)
            remoteViews.setTextViewText(R.id.autofill_title, datasetTitle(account))
            remoteViews.setTextViewText(R.id.autofill_value, CodeFormat.format(code))
            val datasetBuilder = Dataset.Builder(remoteViews)
            for (id in targetIds) {
                datasetBuilder.setValue(id, AutofillValue.forText(code))
            }
            builder.addDataset(datasetBuilder.build())
            added++
            if (added >= MAX_DATASETS) break
        }
        if (added == 0) return null
        return try {
            builder.build()
        } catch (_: Exception) {
            null
        }
    }

    private fun datasetTitle(account: VaultAccount): String {
        val title = account.title()
        val subtitle = account.subtitle()
        val base = if (subtitle.isEmpty()) "AuthX · $title" else "AuthX · $title ($subtitle)"
        return if (account.isHotp) "$base · HOTP #${account.counter}" else base
    }

    /** App label for ranking accounts; falls back to the package name. */
    fun appLabelFor(context: Context, packageName: String?): String? {
        if (packageName.isNullOrBlank()) return null
        return try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        } catch (_: Exception) {
            packageName
        }
    }
}
