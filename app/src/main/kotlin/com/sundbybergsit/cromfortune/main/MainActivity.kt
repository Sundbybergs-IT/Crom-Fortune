package com.sundbybergsit.cromfortune.main

import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.review.ReviewManagerFactory
import com.sundbybergsit.cromfortune.main.navigation.AppNavigation
import com.sundbybergsit.cromfortune.data.portfolio.PortfolioRepository
import com.sundbybergsit.cromfortune.data.portfolio.Taggable
import com.sundbybergsit.cromfortune.data.portfolio.stocks.AssetTransactionRepository
import com.sundbybergsit.cromfortune.main.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val REVIEW_PROMPT_DELAY_MILLIS = 10_000L

class MainActivity : ComponentActivity(), Taggable {

    private val appUpdateManager: AppUpdateManager by lazy {
        AppUpdateManagerFactory.create(this)
    }
    private var updateFlowStarted = false
    private var lastUpdateFlowAttemptVersionCode: Int? = null
    private var updateCheckInProgress = false
    private var updateReadySnackShown = false

    private val activityResultLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result: ActivityResult ->
            updateFlowStarted = false
            if (result.resultCode == RESULT_OK) {
                Log.d(TAG, "Update flow completed.")
            } else {
                Log.d(TAG, "Update flow cancelled or failed. Result code: ${result.resultCode}")
            }
        }

    private val installStateUpdatedListener = InstallStateUpdatedListener { installState ->
        if (installState.installStatus() == InstallStatus.DOWNLOADED) {
            showUpdateReadySnack()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Log.v(TAG, String.format("onCreate(savedInstanceState=[%s])", savedInstanceState))

        setContent {
            AppTheme {
                AppNavigation(portfolioRepository = PortfolioRepository)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (!BuildConfig.DEBUG) {
            appUpdateManager.registerListener(installStateUpdatedListener)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!BuildConfig.DEBUG) {
            checkForAppUpdate()
        }
    }

    override fun onStop() {
        if (!BuildConfig.DEBUG) {
            appUpdateManager.unregisterListener(installStateUpdatedListener)
        }
        super.onStop()
    }

    private fun checkForAppUpdate() {
        if (updateCheckInProgress || updateFlowStarted) return
        updateCheckInProgress = true
        appUpdateManager.appUpdateInfo.addOnSuccessListener { appUpdateInfo ->
            updateCheckInProgress = false
            when {
                appUpdateInfo.installStatus() == InstallStatus.DOWNLOADED -> {
                    showUpdateReadySnack()
                }

                appUpdateInfo.installStatus() == InstallStatus.DOWNLOADING -> {
                    // Flexible updates continue in the background; do not reopen the consent dialog.
                }

                appUpdateInfo.updateAvailability() ==
                    UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                    // The flexible download is already in progress; the listener will report when it is ready.
                }

                appUpdateInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    appUpdateInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                    startFlexibleUpdate(appUpdateInfo)
                }

                else -> scheduleReviewPrompt()
            }
        }.addOnFailureListener { exception ->
            updateCheckInProgress = false
            Log.w(TAG, "Could not check for in-app update.", exception)
            scheduleReviewPrompt()
        }
    }

    private fun startFlexibleUpdate(appUpdateInfo: com.google.android.play.core.appupdate.AppUpdateInfo) {
        val availableVersionCode = appUpdateInfo.availableVersionCode()
        if (updateFlowStarted || lastUpdateFlowAttemptVersionCode == availableVersionCode) return
        updateFlowStarted = true
        lastUpdateFlowAttemptVersionCode = availableVersionCode
        appUpdateManager.startUpdateFlowForResult(
            appUpdateInfo,
            activityResultLauncher,
            AppUpdateOptions.newBuilder(AppUpdateType.FLEXIBLE).build(),
        )
    }

    private fun showUpdateReadySnack() {
        if (updateReadySnackShown) return
        updateReadySnackShown = true
        DialogHandler.showSnack(
            getString(R.string.generic_update_completed),
            getString(R.string.action_install) to {
                appUpdateManager.completeUpdate()
            },
        )
    }

    private fun scheduleReviewPrompt() {
        val policy = ReviewPromptPolicy(
            preferences = getSharedPreferences(ReviewPromptPolicy.PREFERENCES_NAME, Context.MODE_PRIVATE),
            firstInstallTimeMillis = packageManager.getPackageInfo(packageName, 0).firstInstallTime
        )
        val assetCount = AssetTransactionRepository(
            this,
            portfolioName = PortfolioRepository.DEFAULT_PORTFOLIO_NAME
        ).assetIds().size

        if (!policy.isEligible(assetCount)) return

        lifecycleScope.launch {
            delay(REVIEW_PROMPT_DELAY_MILLIS)
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@launch
            if (!policy.isEligible(assetCount)) return@launch

            // Play Review does not report whether the dialog was shown or a review was submitted,
            // so every request must count as an attempt.
            policy.recordAttempt()
            requestReview()
        }
    }

    private fun requestReview() {
        val reviewManager = ReviewManagerFactory.create(this)
        Log.i(TAG, "Requesting the in-app review flow")
        reviewManager.requestReviewFlow().addOnCompleteListener { task ->
            if (task.isSuccessful) {
                reviewManager.launchReviewFlow(this@MainActivity, task.result)
                    .addOnCompleteListener {
                        // The API deliberately does not disclose whether a review was submitted.
                    }
            } else {
                Log.e(TAG, "Could not retrieve reviewInfo", task.exception)
            }
        }
    }
}
