package ru.electronikas.diagonal;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.RelativeLayout;
import android.widget.Toast;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.my.tracker.MyTracker;
import com.my.tracker.MyTrackerConfig;
import com.my.tracker.MyTrackerParams;

import ru.electronikas.ads.AdController;
import ru.electronikas.diagonal.listeners.PlatformListener;
import ru.electronikas.diagonal.settings.Storage;

/**
 * Android entry point.
 *
 * Smart review prompt (this commit):
 *  - maybePromptReview() checks Storage.shouldPromptForReview() and if true,
 *    shows a 3-button AlertDialog: Rate / Later / Never.
 *  - 'Rate' opens the correct store (auto-detected: RuStore or Google Play).
 *  - launchMarket() now auto-detects which store is installed and opens the
 *    right listing. Previously it always used 'market://' which on some
 *    devices only resolves to one store.
 */
public class AndroidLauncher extends AndroidApplication implements PlatformListener {
    private AdController adController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        MyTrackerParams trackerParams = MyTracker.getTrackerParams();
        MyTrackerConfig trackerConfig = MyTracker.getTrackerConfig();
        MyTracker.initTracker("95574106897946621826", getApplication());

        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        RelativeLayout layout = new RelativeLayout(this);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN);
        View gameView = initializeForView(new Di2048Game(this), config);

        // Track app launch AFTER initializeForView() — Gdx.app is null before
        // this call, and Storage.trackAppLaunch() uses Gdx.app.getPreferences().
        Storage.trackAppLaunch();

        layout.setLayoutParams(new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.MATCH_PARENT,
                RelativeLayout.LayoutParams.MATCH_PARENT));
        layout.addView(gameView);

        adController = new AdController(this, layout);
        adController.initAd();

        setContentView(layout);

        // Register debug BroadcastReceiver for testing the smart review prompt.
        // Usage:
        //   adb shell am broadcast -a ru.electronikas.diagonal.DEBUG_REVIEW \
        //     --es action "reset" -p ru.electronikas.diagonal
        //   adb shell am broadcast -a ru.electronikas.diagonal.DEBUG_REVIEW \
        //     --es action "set_loyal" -p ru.electronikas.diagonal
        //   adb shell am broadcast -a ru.electronikas.diagonal.DEBUG_REVIEW \
        //     --es action "trigger" -p ru.electronikas.diagonal
        registerReceiver(debugReviewReceiver,
                new IntentFilter("ru.electronikas.diagonal.DEBUG_REVIEW"),
                Context.RECEIVER_EXPORTED);
    }

    /**
     * Debug receiver for testing the smart review prompt without waiting
     * 2 days / 3 launches / 3 games.
     *
     * Commands (via 'adb shell am broadcast'):
     *   action=reset       — clear all review tracking (launchCount, gamesCompleted,
     *                        firstLaunchTime, reviewRequestCount, etc.) so the
     *                        prompt can fire again from scratch.
     *   action=set_loyal   — set launchCount=5, gamesCompleted=5, firstLaunchTime=3
     *                        days ago, clear reviewDeclined/reviewDone. This makes
     *                        shouldPromptForReview() return true on the next trigger.
     *   action=trigger     — force-show the review dialog NOW, bypassing all criteria.
     *                        Useful for verifying the dialog UI + store detection.
     */
    private final BroadcastReceiver debugReviewReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String action = intent.getStringExtra("action");
            if (action == null) action = "trigger";

            switch (action) {
                case "reset":
                    // Clear all review-related prefs
                    Storage.setReviewDeclined(false);
                    Storage.setReviewDone(false);
                    Storage.recordReviewRequest(); // resets lastRequestTime to now
                    // Reset tracking counters
                    Storage.resetReviewTracking();
                    Toast.makeText(context, "Review tracking reset", Toast.LENGTH_SHORT).show();
                    break;

                case "set_loyal":
                    // Set loyal-player values so shouldPromptForReview() returns true
                    Storage.setReviewDeclined(false);
                    Storage.setReviewDone(false);
                    Storage.resetReviewTracking();
                    Storage.setLoyalForTesting();
                    Toast.makeText(context, "Set loyal player for review test", Toast.LENGTH_SHORT).show();
                    break;

                case "trigger":
                    // Force-show the dialog regardless of criteria
                    runOnUiThread(() -> {
                        Storage.setReviewDeclined(false);
                        Storage.setReviewDone(false);
                        Storage.resetReviewLastRequestTime();
                        maybePromptReview();
                    });
                    Toast.makeText(context, "Triggering review prompt", Toast.LENGTH_SHORT).show();
                    break;

                default:
                    Toast.makeText(context, "Unknown action: " + action, Toast.LENGTH_SHORT).show();
                    break;
            }
        }
    };

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(debugReviewReceiver);
        } catch (IllegalArgumentException e) {
            // Receiver wasn't registered — ignore
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (adController != null) {
            adController.onPause();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (adController != null) {
            adController.onResume();
        }
    }

    @Override
    public void share() {
        Uri screenshotUri = Uri.fromFile(getFileStreamPath("mypixmap.png"));
        Intent sharingIntent = new Intent(Intent.ACTION_SEND);
        sharingIntent.setType("image/png");
        String shareBody = "" + getText(R.string.share_text) +
                getText(R.string.referer_share);
        sharingIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, getText(R.string.app_name));
        sharingIntent.putExtra(android.content.Intent.EXTRA_TEXT, shareBody);
        sharingIntent.putExtra(android.content.Intent.EXTRA_STREAM, screenshotUri);
        startActivity(Intent.createChooser(sharingIntent, "Share via"));
    }

    @Override
    public void rate() {
        MyTracker.trackEvent("userRateAppOnClBut");
        launchMarket();
    }

    @Override
    public void showBanner() {
    }

    @Override
    public void hideBanner() {
    }

    @Override
    public void showFullScr() {
        adController.showRewardVideo(null);
    }

    @Override
    public void showInterstitial() {
        adController.showInterstitialVideo();
    }

    @Override
    public void showRewardVideo(Runnable onReward) {
        adController.showRewardVideo(onReward);
    }

    @Override
    public void onGameOver() {
        adController.maybeShowInterstitialOnGameOver();
    }

    // =====================================================================
    // Smart review prompt
    // =====================================================================

    @Override
    public void maybePromptReview() {
        if (!Storage.shouldPromptForReview()) {
            return;
        }
        // Record the request immediately so we don't ask again for 7 days
        // even if the user dismisses the dialog.
        Storage.recordReviewRequest();
        MyTracker.trackEvent("ReviewPromptShown");

        runOnUiThread(() -> {
            String title = getString(R.string.review_prompt_title);
            String message = getString(R.string.review_prompt_message);
            String rateBtn = getString(R.string.review_prompt_rate);
            String laterBtn = getString(R.string.review_prompt_later);
            String neverBtn = getString(R.string.review_prompt_never);

            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle(title)
                    .setMessage(message)
                    .setPositiveButton(rateBtn, (d, which) -> {
                        Storage.setReviewDone(true);
                        MyTracker.trackEvent("ReviewPromptAccepted");
                        launchMarket();
                    })
                    .setNegativeButton(neverBtn, (d, which) -> {
                        Storage.setReviewDeclined(true);
                        MyTracker.trackEvent("ReviewPromptDeclined");
                    })
                    .setNeutralButton(laterBtn, (d, which) -> {
                        // Do nothing — will ask again in 7 days (already recorded above)
                        MyTracker.trackEvent("ReviewPromptLater");
                    })
                    .setCancelable(false)
                    .create();
            dialog.show();
        });
    }

    @Override
    public void trackEvent(String eventId) {
        MyTracker.trackEvent(eventId);
    }

    // =====================================================================
    // Store detection + market launcher
    // =====================================================================

    /**
     * Detect which app store is installed and open the app's listing there.
     *
     * Priority:
     *   1. RuStore  — if 'ru.rustore.sdk' package is installed
     *   2. Google Play — if 'com.android.vending' package is installed
     *   3. Fallback — try generic 'market://' intent, then web URLs
     *
     * Previously this always used 'market://details?id=...' which on some
     * devices only resolves to one store (e.g. RuStore on Russian devices
     * without Google Play, or Google Play on international devices without
     * RuStore). Now we check which store is actually installed.
     */
    private void launchMarket() {
        String packageName = getPackageName();

        // 1. Try RuStore
        if (isPackageInstalled("ru.rustore.sdk")) {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setData(Uri.parse("rustore://apps?package=" + packageName));
                intent.setPackage("ru.rustore.sdk");
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                return;
            } catch (ActivityNotFoundException e) {
                // RuStore app exists but can't handle this intent — fall through
            }
        }

        // 2. Try Google Play
        if (isPackageInstalled("com.android.vending")) {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setData(Uri.parse("market://details?id=" + packageName));
                intent.setPackage("com.android.vending");
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
                return;
            } catch (ActivityNotFoundException e) {
                // GP app exists but can't handle — fall through
            }
        }

        // 3. Try generic market:// (any store that registered for it)
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("market://details?id=" + packageName));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return;
        } catch (ActivityNotFoundException e) {
            // No market app at all
        }

        // 4. Last resort: open Google Play web URL in browser
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setData(Uri.parse("https://play.google.com/store/apps/details?id=" + packageName));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            runOnUiThread(() -> Toast.makeText(this,
                    "Unable to find market app", Toast.LENGTH_LONG).show());
        }
    }

    /** Check if a package (app) is installed on the device. */
    private boolean isPackageInstalled(String packageName) {
        try {
            getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private boolean isExitReady = false;

    @Override
    public void onBackPressed() {
        if (isExitReady) {
            onExit();
            return;
        }
        adController.showInterstitialVideo();
        Toast.makeText(AndroidLauncher.this, getString(R.string.onExitToast), Toast.LENGTH_SHORT).show();
        isExitReady = true;
    }

    public void onExit() {
        super.onBackPressed();
    }
}
