package ru.electronikas.diagonal.model;

/**
 * Persisted active resources (preferences keys).
 *
 * Removed in P0-10 (billing/adware cleanup):
 *  - noAdsTime  (was: end-of-paid-ad-removal timestamp)
 *  - isAdware   (was: true while ads are suppressed by paid purchase)
 *
 * Added in smart-review-prompt:
 *  - firstLaunchTime       (long, epoch ms — set once on first create())
 *  - launchCount           (int — incremented on every create())
 *  - gamesCompleted        (int — incremented on every game-over)
 *  - reviewRequestCount    (int — how many times we asked for a review)
 *  - reviewLastRequestTime (long, epoch ms — when we last asked)
 *  - reviewDeclined        (boolean — user clicked 'Never ask again')
 *  - reviewDone            (boolean — user clicked 'Rate' and we opened the store)
 */
public enum ActiveRes {
    record,
    gameFieldType,
    firstLaunchTime,
    launchCount,
    gamesCompleted,
    reviewRequestCount,
    reviewLastRequestTime,
    reviewDeclined,
    reviewDone
}
