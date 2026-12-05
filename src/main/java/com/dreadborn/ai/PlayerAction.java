package com.dreadborn.ai;

/** Player actions that affect the relationship score. */
public enum PlayerAction {
    FEED_ANIMAL(5),
    DEFEAT_HOSTILE(5),
    DEFEND_VILLAGE(15),
    HELP(10),
    HARM(-10);

    private final int scoreChange;

    PlayerAction(int scoreChange) {
        this.scoreChange = scoreChange;
    }

    public int getScoreChange() {
        return scoreChange;
    }
}
