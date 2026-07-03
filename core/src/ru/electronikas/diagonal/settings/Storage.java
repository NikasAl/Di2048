package ru.electronikas.diagonal.settings;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.utils.Json;

import ru.electronikas.diagonal.Di2048Game;
import ru.electronikas.diagonal.model.ActiveRes;
import ru.electronikas.diagonal.model.DiGameModel;

/**
 * Persisted game state wrapper around libGDX Preferences.
 *
 * Removed in P0-10 (billing/adware cleanup):
 *  - setShowAds(boolean)
 *  - isAdWareShowing()
 *  - setNoAdTime()
 *  - isNoAdTimeOver()
 *  - java.util.Calendar / java.util.Date imports
 */
public class Storage {
    public static final float DEFAULT_VAL = 0.3f;

    private static final String PREFS_NAME = "prefs_di2048";
    private static final String SOUND_VOLUME = "soundVolume";
    private static final String GAME_MODEL_JSON = "game_";
    private static final String SAVE_GAME_MODEL_JSON = "memgame_";

    private static Preferences prefs;

    private static Preferences getPrefs() {
        if (prefs == null)
            prefs = Gdx.app.getPreferences(PREFS_NAME);
        return prefs;
    }

    public static float getSoundVolume() {
        return getPrefs().getFloat(SOUND_VOLUME, DEFAULT_VAL);
    }

    public static void setSoundVolume(float volume) {
        getPrefs().putFloat(SOUND_VOLUME, volume);
        getPrefs().flush();
    }

    public static <T> void saveParam(ActiveRes activeResource, T storingParam) {
        if (storingParam instanceof Boolean) {
            getPrefs().putBoolean(activeResource.name(), (Boolean) storingParam);
        }

        if (storingParam instanceof Integer)
            getPrefs().putInteger(activeResource.name(), (Integer) storingParam);

        if (storingParam instanceof Long)
            getPrefs().putLong(activeResource.name(), (Long) storingParam);

        if (storingParam instanceof String)
            getPrefs().putString(activeResource.name(), (String) storingParam);

        getPrefs().flush();
    }

    public static Boolean getBoolParam(ActiveRes activeResource, boolean b) {
        return getPrefs().getBoolean(activeResource.name(), b);
    }

    public static Integer getIntParam(ActiveRes activeResource) {
        if (activeResource.equals(ActiveRes.gameFieldType))
            return getPrefs().getInteger(activeResource.name(), 4);
        return getPrefs().getInteger(activeResource.name(), 0);
    }

    public static String getStrParam(ActiveRes activeResource) {
        return getPrefs().getString(activeResource.name(), "");
    }

    private static Json json = new Json();
    public static DiGameModel getGameFromFileByFieldSize(Integer fieldSize) {
        String gameStringJSON = getPrefs().getString(GAME_MODEL_JSON + fieldSize, "");
        if (!"".equals(gameStringJSON)) {
            DiGameModel diGameModel = json.fromJson(DiGameModel.class, gameStringJSON);
            return diGameModel;
        } else {
            return new DiGameModel(fieldSize);
        }
    }

    public static DiGameModel getMSavedGame() {
        String gameStringJSON = getPrefs().getString(SAVE_GAME_MODEL_JSON + getCurrentFieldType(), "");
        if (!"".equals(gameStringJSON)) {
            DiGameModel diGameModel = json.fromJson(DiGameModel.class, gameStringJSON);
            return diGameModel;
        } else {
            return new DiGameModel(getCurrentFieldType());
        }
    }

    public static int getCurrentFieldType() {
        return getIntParam(ActiveRes.gameFieldType);
    }

    public static void saveGameState(DiGameModel diGameModel) {
        String gameJSON = json.prettyPrint(diGameModel);
        getPrefs().putString(GAME_MODEL_JSON + getCurrentFieldType(), gameJSON);
        getPrefs().flush();
    }

    public static void saveGameStateM() {
        DiGameModel currentGame = Di2048Game.game.diGameModel;
        String gameJSON = json.prettyPrint(currentGame);
        getPrefs().putString(SAVE_GAME_MODEL_JSON + getCurrentFieldType(), gameJSON);
        getPrefs().flush();
    }

    public static void resetCurrentGame() {
        getPrefs().putString(GAME_MODEL_JSON + getCurrentFieldType(), "");
        getPrefs().flush();
    }

    public static Integer getRecord() {
        return getPrefs().getInteger(ActiveRes.record.name() + getCurrentFieldType(), 0);
    }

    public static void saveScoreAsRecord(int score) {
        getPrefs().putInteger(ActiveRes.record.name() + getCurrentFieldType(), score);
        getPrefs().flush();
    }

    public static void setFieldType(int fieldType) {
        saveParam(ActiveRes.gameFieldType, fieldType);
    }

    // ===== Smart review prompt: loyalty tracking =====

    private static final String LAUNCH_COUNT_KEY = "launchCount";
    private static final String FIRST_LAUNCH_TIME_KEY = "firstLaunchTime";
    private static final String GAMES_COMPLETED_KEY = "gamesCompleted";
    private static final String REVIEW_REQUEST_COUNT_KEY = "reviewRequestCount";
    private static final String REVIEW_LAST_REQUEST_TIME_KEY = "reviewLastRequestTime";
    private static final String REVIEW_DECLINED_KEY = "reviewDeclined";
    private static final String REVIEW_DONE_KEY = "reviewDone";

    /** Increment launch counter; set firstLaunchTime on the very first call. */
    public static void trackAppLaunch() {
        long now = System.currentTimeMillis();
        if (getPrefs().getLong(FIRST_LAUNCH_TIME_KEY, 0) == 0) {
            getPrefs().putLong(FIRST_LAUNCH_TIME_KEY, now);
        }
        int count = getPrefs().getInteger(LAUNCH_COUNT_KEY, 0);
        getPrefs().putInteger(LAUNCH_COUNT_KEY, count + 1);
        getPrefs().flush();
    }

    /** Increment games-completed counter. Called on every game-over. */
    public static void trackGameCompleted() {
        int count = getPrefs().getInteger(GAMES_COMPLETED_KEY, 0);
        getPrefs().putInteger(GAMES_COMPLETED_KEY, count + 1);
        getPrefs().flush();
    }

    public static int getLaunchCount() {
        return getPrefs().getInteger(LAUNCH_COUNT_KEY, 0);
    }

    public static long getFirstLaunchTime() {
        return getPrefs().getLong(FIRST_LAUNCH_TIME_KEY, 0);
    }

    public static int getGamesCompleted() {
        return getPrefs().getInteger(GAMES_COMPLETED_KEY, 0);
    }

    public static boolean isReviewDeclined() {
        return getPrefs().getBoolean(REVIEW_DECLINED_KEY, false);
    }

    public static boolean isReviewDone() {
        return getPrefs().getBoolean(REVIEW_DONE_KEY, false);
    }

    public static int getReviewRequestCount() {
        return getPrefs().getInteger(REVIEW_REQUEST_COUNT_KEY, 0);
    }

    public static long getReviewLastRequestTime() {
        return getPrefs().getLong(REVIEW_LAST_REQUEST_TIME_KEY, 0);
    }

    public static void setReviewDeclined(boolean declined) {
        getPrefs().putBoolean(REVIEW_DECLINED_KEY, declined);
        getPrefs().flush();
    }

    public static void setReviewDone(boolean done) {
        getPrefs().putBoolean(REVIEW_DONE_KEY, done);
        getPrefs().flush();
    }

    /** Record that we asked for a review (increment count + set timestamp). */
    public static void recordReviewRequest() {
        int count = getPrefs().getInteger(REVIEW_REQUEST_COUNT_KEY, 0);
        getPrefs().putInteger(REVIEW_REQUEST_COUNT_KEY, count + 1);
        getPrefs().putLong(REVIEW_LAST_REQUEST_TIME_KEY, System.currentTimeMillis());
        getPrefs().flush();
    }

    // ===== Debug helpers for testing the smart review prompt =====

    /** Reset all review tracking counters to zero. */
    public static void resetReviewTracking() {
        getPrefs().putInteger(LAUNCH_COUNT_KEY, 0);
        getPrefs().putInteger(GAMES_COMPLETED_KEY, 0);
        getPrefs().putLong(FIRST_LAUNCH_TIME_KEY, 0);
        getPrefs().putInteger(REVIEW_REQUEST_COUNT_KEY, 0);
        getPrefs().putLong(REVIEW_LAST_REQUEST_TIME_KEY, 0);
        getPrefs().putBoolean(REVIEW_DECLINED_KEY, false);
        getPrefs().putBoolean(REVIEW_DONE_KEY, false);
        getPrefs().flush();
    }

    /** Set loyal-player values so shouldPromptForReview() returns true. */
    public static void setLoyalForTesting() {
        long threeDaysAgo = System.currentTimeMillis() - 3L * 24 * 60 * 60 * 1000;
        getPrefs().putLong(FIRST_LAUNCH_TIME_KEY, threeDaysAgo);
        getPrefs().putInteger(LAUNCH_COUNT_KEY, 5);
        getPrefs().putInteger(GAMES_COMPLETED_KEY, 5);
        getPrefs().putLong(REVIEW_LAST_REQUEST_TIME_KEY, 0); // never asked
        getPrefs().flush();
    }

    /** Reset the last-request timestamp so the 7-day cooldown is cleared. */
    public static void resetReviewLastRequestTime() {
        getPrefs().putLong(REVIEW_LAST_REQUEST_TIME_KEY, 0);
        getPrefs().flush();
    }

    /**
     * Check whether the player is 'loyal enough' to be asked for a review.
     * Criteria (ALL must be true):
     *   - launchCount >= 3        (played at least 3 sessions)
     *   - daysSinceFirstLaunch >= 2  (at least 2 days since first install)
     *   - gamesCompleted >= 3     (finished at least 3 games)
     *   - !reviewDeclined          (hasn't clicked 'Never ask again')
     *   - !reviewDone              (hasn't already rated)
     *   - daysSinceLastRequest >= 7 OR never asked before
     */
    public static boolean shouldPromptForReview() {
        if (isReviewDeclined() || isReviewDone()) return false;

        int launches = getLaunchCount();
        int games = getGamesCompleted();
        long firstLaunch = getFirstLaunchTime();
        long now = System.currentTimeMillis();

        long daysSinceFirstLaunch = (now - firstLaunch) / (1000L * 60 * 60 * 24);
        long lastRequest = getReviewLastRequestTime();
        long daysSinceLastRequest = lastRequest == 0 ? Long.MAX_VALUE
                : (now - lastRequest) / (1000L * 60 * 60 * 24);

        return launches >= 3
                && daysSinceFirstLaunch >= 2
                && games >= 3
                && daysSinceLastRequest >= 7;
    }
}
