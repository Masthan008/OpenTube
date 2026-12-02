package io.github.aedev.flow.updater

import android.app.ActivityOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import androidx.core.content.IntentCompat
import dagger.hilt.android.AndroidEntryPoint
import io.github.aedev.flow.data.update.InstallEvent
import javax.inject.Inject

/** Receives the installer session's result: shows the system confirmation, or records a cancel or failure. */
@AndroidEntryPoint
class UpdateInstallReceiver : BroadcastReceiver() {
    @Inject
    lateinit var installer: AppUpdateInstaller

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                installer.onEvent(InstallEvent.NeedsConfirmation)
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let { confirm ->
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val options =
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                            @Suppress("DEPRECATION")
                            ActivityOptions
                                .makeBasic()
                                .apply {
                                    setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                                }.toBundle()
                        } else {
                            null
                        }
                    try {
                        context.startActivity(confirm, options)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to launch installer confirmation activity, falling back to direct install", e)
                        installer.installDirectly()
                    }
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                // Success: package manager handles restarting/updating
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                installer.onEvent(InstallEvent.Aborted)
            }

            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Log.w(TAG, "Update install failed ($status): $message. Falling back to direct install.")
                installer.onEvent(InstallEvent.Rejected)
                installer.installDirectly()
            }
        }
    }

    private companion object {
        const val TAG = "UpdateInstallReceiver"
    }
}
