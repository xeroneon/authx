package dev.xeroneon.authx.autofill

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.assist.AssistStructure
import android.content.Intent
import android.os.Build
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillId
import android.widget.RemoteViews
import dev.xeroneon.authx.R
import dev.xeroneon.authx.core.OtpFieldMatcher
import dev.xeroneon.authx.platform.VaultSession

/**
 * AutofillService for OTP fields. When AuthX's vault is unlocked in the running app it offers
 * one dataset per account (accounts matching the requesting app first; code computed fresh
 * for the fill request). When locked it offers an "Unlock AuthX" authentication flow
 * ([AutofillAuthActivity]) that decrypts the vault just for that fill and never stores
 * anything from the target app.
 */
class AuthxAutofillService : AutofillService() {

    override fun onFillRequest(request: FillRequest, cancellationSignal: CancellationSignal, callback: FillCallback) {
        try {
            val structure = request.fillContexts.lastOrNull()?.structure
            if (structure == null) {
                callback.onSuccess(null)
                return
            }
            val pkg = structure.activityComponent?.packageName
            if (pkg == null || pkg == packageName) {
                callback.onSuccess(null)
                return
            }
            val targetIds = collectOtpFieldIds(structure)
            if (targetIds.isEmpty()) {
                callback.onSuccess(null)
                return
            }
            val appLabel = AutofillResponses.appLabelFor(this, pkg)
            val accounts = VaultSession.accountsSnapshot()
            if (accounts == null) {
                val authIntent = Intent(this, AutofillAuthActivity::class.java)
                    .putParcelableArrayListExtra(AutofillAuthActivity.EXTRA_FIELD_IDS, ArrayList(targetIds))
                    .putExtra(AutofillAuthActivity.EXTRA_APP_LABEL, appLabel)
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    0,
                    authIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                )
                val presentation = RemoteViews(packageName, R.layout.autofill_dataset).apply {
                    setTextViewText(R.id.autofill_title, "Unlock AuthX")
                    setTextViewText(R.id.autofill_value, "Tap to verify")
                }
                val builder = FillResponse.Builder()
                setAuthenticationCompat(builder, targetIds.toTypedArray(), pendingIntent, presentation)
                callback.onSuccess(builder.build())
                return
            }
            val response = AutofillResponses.build(this, accounts, targetIds, appLabel)
            if (response == null) {
                callback.onSuccess(null)
            } else {
                callback.onSuccess(response)
            }
        } catch (e: Exception) {
            callback.onFailure(e.message ?: "Autofill failed")
        }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        // AuthX never stores credentials from other apps.
        callback.onSuccess()
    }

    /**
     * API 30+ takes an IntentSender + presentation RemoteViews. API 26–29 only had the
     * (AutofillId[], PendingIntent) overload, which later SDK stubs no longer expose, so it is
     * invoked reflectively there.
     */
    private fun setAuthenticationCompat(
        builder: FillResponse.Builder,
        ids: Array<AutofillId>,
        pendingIntent: PendingIntent,
        presentation: RemoteViews,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAuthentication(ids, pendingIntent.intentSender, presentation)
            return
        }
        try {
            val method = FillResponse.Builder::class.java.getMethod(
                "setAuthentication",
                Array<AutofillId>::class.java,
                PendingIntent::class.java,
            )
            method.invoke(builder, ids, pendingIntent)
        } catch (_: Throwable) {
        }
    }

    @SuppressLint("NewApi")
    private fun collectOtpFieldIds(structure: AssistStructure): List<AutofillId> {
        val ids = ArrayList<AutofillId>()
        fun visit(node: AssistStructure.ViewNode) {
            val id = node.autofillId
            if (id != null) {
                val hints = node.autofillHints?.toList() ?: emptyList()
                val editable = node.inputType != 0 || node.className?.contains("EditText", ignoreCase = true) == true
                if (OtpFieldMatcher.isOtpField(
                        hints = hints,
                        inputType = node.inputType,
                        hintText = node.hint,
                        idEntry = node.idEntry,
                        className = node.className,
                        contentDescription = node.contentDescription?.toString(),
                        isEditable = editable,
                    )
                ) {
                    if (!ids.contains(id)) ids.add(id)
                }
            }
            for (i in 0 until node.childCount) {
                visit(node.getChildAt(i))
            }
        }
        for (w in 0 until structure.windowNodeCount) {
            val root = structure.getWindowNodeAt(w).rootViewNode ?: continue
            visit(root)
        }
        return ids
    }
}
