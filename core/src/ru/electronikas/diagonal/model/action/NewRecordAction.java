package ru.electronikas.diagonal.model.action;

import ru.electronikas.diagonal.model.CellModel;
import ru.electronikas.diagonal.model.Pos;

/**
 * Fired when the player's current score exceeds the stored record for the
 * first time in a game session. Triggers a 'New Record!' toast/popup and
 * the smart review prompt (if the player is loyal enough).
 *
 * Only fired ONCE per game session — subsequent score increases within the
 * same game do NOT fire it again (the DiGameModel.newRecordShownThisGame
 * flag guards against duplicates).
 */
public class NewRecordAction implements DiAction {
    private final int score;

    public NewRecordAction(int score) {
        this.score = score;
    }

    @Override
    public Pos newPos() {
        return null;
    }

    @Override
    public int getValue() {
        return score;
    }

    @Override
    public CellModel cellModel() {
        return null;
    }

    @Override
    public ActType type() {
        return ActType.newRecord;
    }
}
