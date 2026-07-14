package ru.electronikas.diagonal;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.badlogic.gdx.Gdx;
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
        MyTracker.trackEvent("ShareClicked");

        // Read current score and record from libGDX preferences (same prefs as Storage).
        com.badlogic.gdx.Preferences prefs = Gdx.app.getPreferences("prefs_di2048");
        int fieldType = prefs.getInteger("gameFieldType", 4);
        int record = prefs.getInteger("record" + fieldType, 0);

        // Build share text: base message + score/record + store link.
        String storeUrl = getStoreShareUrl();
        String shareBody = getString(R.string.share_text)
                + "\n"
                + getString(R.string.share_score_label) + " " + record
                + "\n"
                + storeUrl;

        Intent sharingIntent = new Intent(Intent.ACTION_SEND);
        sharingIntent.setType("text/plain");
        sharingIntent.putExtra(android.content.Intent.EXTRA_SUBJECT, getString(R.string.app_name));
        sharingIntent.putExtra(android.content.Intent.EXTRA_TEXT, shareBody);

        // Try to attach a screenshot if it exists.
        try {
            java.io.File screenshotFile = getFileStreamPath("mypixmap.png");
            if (screenshotFile.exists() && screenshotFile.length() > 0) {
                // Android 7+ requires FileProvider for sharing file:// URIs via Intent.
                // Using content:// URI through FileProvider.
                Uri screenshotUri = androidx.core.content.FileProvider.getUriForFile(
                        this, getPackageName() + ".fileprovider", screenshotFile);
                sharingIntent.setType("image/*");
                sharingIntent.putExtra(android.content.Intent.EXTRA_STREAM, screenshotUri);
                sharingIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
        } catch (Exception e) {
            Gdx.app.log("AndroidLauncher", "Screenshot not available for share: " + e.getMessage());
        }

        startActivity(Intent.createChooser(sharingIntent, getString(R.string.share_via)));
    }

    /**
     * Get the store URL for sharing, auto-detecting which store is installed.
     * Priority: RuStore > Google Play > generic market web URL.
     */
    private String getStoreShareUrl() {
        String packageName = getPackageName();
        if (isInstalledFromRuStore() || isPackageInstalled("ru.vk.store")) {
            return "https://apps.rustore.ru/app/" + packageName;
        }
        if (isPackageInstalled("com.android.vending")) {
            return "https://play.google.com/store/apps/details?id=" + packageName;
        }
        // Fallback: Google Play web URL (works in any browser)
        return "https://play.google.com/store/apps/details?id=" + packageName;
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
        Storage.recordReviewRequest();
        MyTracker.trackEvent("ReviewPromptShown");

        runOnUiThread(() -> showReviewDialog());
    }

    /**
     * Custom-styled review dialog — replaces the default AlertDialog with a
     * visually appealing dialog that matches the game's dark-navy theme.
     *
     * Features:
     *   - Dark navy background (#1A1F33) with 24dp rounded corners
     *   - Large star emoji in the title
     *   - White title (bold, 20sp) + light-gray message (16sp)
     *   - Three buttons in a horizontal row:
     *       [ Never ]  [ Later ]  [ Rate ★ ] (green, prominent)
     *   - Rate button is green (#4CAF50) to draw the eye
     *   - Never button is muted gray to de-emphasize
     *   - Later button is a subtle outline style
     */
    private void showReviewDialog() {
        // Colors matching the game's palette
        int bgColor = Color.parseColor("#1A1F33");      // dark navy (same as glClearColor)
        int titleColor = Color.parseColor("#FFFFFF");
        int msgColor = Color.parseColor("#B0BEC5");      // light blue-gray
        int rateColor = Color.parseColor("#4CAF50");     // green
        int laterColor = Color.parseColor("#FFFFFF");    // white — was too dark to read
        int neverColor = Color.parseColor("#FFFFFF");    // white — was too dark to read
        int cornerRadius = dpToPx(24);

        // --- Build the rounded background drawable ---
        GradientDrawable bgDrawable = new GradientDrawable();
        bgDrawable.setColor(bgColor);
        bgDrawable.setCornerRadius(cornerRadius);
        bgDrawable.setStroke(dpToPx(1), Color.parseColor("#304060")); // subtle border

        // --- Build the content layout ---
        int pad = dpToPx(24);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(pad, pad, pad, pad);
        content.setBackground(bgDrawable);

        // Star icon (emoji — works on Android 6+, we use the text star fallback)
        TextView starView = new TextView(this);
        starView.setText("★");
        starView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 40);
        starView.setTextColor(Color.parseColor("#FFD54F")); // warm gold
        starView.setGravity(Gravity.CENTER);
        starView.setPadding(0, 0, 0, dpToPx(8));
        content.addView(starView);

        // Title
        TextView titleView = new TextView(this);
        titleView.setText(getString(R.string.review_prompt_title));
        titleView.setTextColor(titleColor);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        titleView.setTypeface(null, Typeface.BOLD);
        titleView.setGravity(Gravity.CENTER);
        titleView.setPadding(0, 0, 0, dpToPx(8));
        content.addView(titleView);

        // Message
        TextView msgView = new TextView(this);
        msgView.setText(getString(R.string.review_prompt_message));
        msgView.setTextColor(msgColor);
        msgView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        msgView.setGravity(Gravity.CENTER);
        msgView.setPadding(0, 0, 0, dpToPx(20));
        content.addView(msgView);

        // --- Button row ---
        LinearLayout buttonRow = new LinearLayout(this);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.CENTER);
        buttonRow.setWeightSum(3);

        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        btnParams.setMargins(dpToPx(4), 0, dpToPx(4), 0);

        // "Never" button — muted, small
        Button neverBtn = createDialogButton(
                getString(R.string.review_prompt_never), neverColor, false);
        neverBtn.setOnClickListener(v -> {
            Storage.setReviewDeclined(true);
            MyTracker.trackEvent("ReviewPromptDeclined");
            dismissDialog();
        });

        // "Later" button — outline style
        Button laterBtn = createDialogButton(
                getString(R.string.review_prompt_later), laterColor, false);
        laterBtn.setOnClickListener(v -> {
            MyTracker.trackEvent("ReviewPromptLater");
            dismissDialog();
        });

        // "Rate" button — prominent green
        Button rateBtn = createDialogButton(
                getString(R.string.review_prompt_rate), rateColor, true);
        rateBtn.setOnClickListener(v -> {
            Storage.setReviewDone(true);
            MyTracker.trackEvent("ReviewPromptAccepted");
            dismissDialog();
            launchMarket();
        });

        buttonRow.addView(neverBtn, btnParams);
        buttonRow.addView(laterBtn, btnParams);
        buttonRow.addView(rateBtn, btnParams);
        content.addView(buttonRow);

        // --- Create and show the Dialog ---
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        dialog.setCancelable(false);
        dialog.setCanceledOnTouchOutside(false);

        // Make the dialog window background transparent so the rounded
        // corners of our content layout are visible.
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawableResource(android.R.color.transparent);
            // Width: 90% of screen, wrap content height
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88);
            lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
            window.setAttributes(lp);
        }

        reviewDialog = dialog;
        dialog.show();
    }

    /** Reference to the current review dialog, so dismissDialog() can close it. */
    private Dialog reviewDialog = null;

    private void dismissDialog() {
        if (reviewDialog != null && reviewDialog.isShowing()) {
            reviewDialog.dismiss();
            reviewDialog = null;
        }
    }

    /**
     * Create a styled button for the review dialog.
     * @param text       Button label
     * @param color      Background color (or border color if prominent=false)
     * @param prominent  If true: filled background with white text.
     *                   If false: outline style with colored text.
     */
    private Button createDialogButton(String text, int color, boolean prominent) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setAllCaps(false);
        btn.setPadding(dpToPx(8), dpToPx(10), dpToPx(8), dpToPx(10));
        btn.setMinimumHeight(dpToPx(44));

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setCornerRadius(dpToPx(12));

        if (prominent) {
            btnBg.setColor(color);
            btn.setTextColor(Color.WHITE);
            btn.setTypeface(null, Typeface.BOLD);
        } else {
            btnBg.setColor(Color.parseColor("#2D4060")); // brighter dark blue fill (was #22334A)
            btnBg.setStroke(dpToPx(1), Color.parseColor("#5A7AA0")); // brighter outline
            btn.setTextColor(color);
        }

        // Use setBackground on API 16+
        btn.setBackground(btnBg);
        return btn;
    }

    /** Convert dp to pixels. */
    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density + 0.5f);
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
     *   1. RuStore  — if the app was installed FROM RuStore (checked via
     *      getInstallSourceInfo), OR if the RuStore app is installed
     *      (package 'ru.vk.store' or 'ru.ru.store').
     *   2. Google Play — if 'com.android.vending' (Google Play Store) is installed
     *   3. Fallback — try generic 'market://' intent, then web URLs
     *
     * Previously this checked 'ru.rustore.sdk' which is the SDK package name,
     * NOT the RuStore app package name — so the check always failed on devices
     * where RuStore was installed, and the code fell through to Google Play.
     */
    private void launchMarket() {
        String packageName = getPackageName();

        // 1. Try RuStore — check if installed FROM RuStore, or if the RuStore
        //    app is installed (package 'ru.vk.store' — the actual app, not
        //    'ru.rustore.sdk' which is the SDK library).
        if (isInstalledFromRuStore() || isPackageInstalled("ru.vk.store")) {
            try {
                Intent intent = new Intent(Intent.ACTION_VIEW);
                intent.setData(Uri.parse("rustore://apps?package=" + packageName));
                intent.setPackage("ru.vk.store");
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

    /**
     * Check if THIS app was installed from RuStore.
     * Uses PackageManager.getInstallSourceInfo() which returns the package name
     * of the installer. RuStore's installer package is 'ru.vk.store'.
     *
     * This is more reliable than checking if the RuStore app is installed —
     * on devices with both RuStore and Google Play, we want to direct the user
     * to the store they actually installed from.
     */
    private boolean isInstalledFromRuStore() {
        try {
            String installer = getPackageManager().getInstallerPackageName(getPackageName());
            if (installer == null) return false;
            // RuStore installer package names: 'ru.vk.store' (current), 'ru.rustore.sdk' (legacy)
            return installer.equals("ru.vk.store")
                    || installer.equals("ru.rustore.sdk")
                    || installer.contains("rustore");
        } catch (IllegalArgumentException e) {
            // getInstallerPackageName can throw on some devices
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
