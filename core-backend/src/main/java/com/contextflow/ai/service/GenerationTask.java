package com.contextflow.ai.service;

public enum GenerationTask {
    MAIN_STAGE_CONDENSATION,
    SUB_BRANCH_CHERRY_PICK_CONDENSE,
    SUB_BRANCH_CONDENSE_ALL,
    CHAPTER_TOPIC_DETECTION,
    CHAPTER_SUMMARY_GENERATION;

    public boolean isCondense() {
        return this == MAIN_STAGE_CONDENSATION
                || this == SUB_BRANCH_CHERRY_PICK_CONDENSE
                || this == SUB_BRANCH_CONDENSE_ALL;
    }

    public String scope() {
        if (this == SUB_BRANCH_CHERRY_PICK_CONDENSE || this == SUB_BRANCH_CONDENSE_ALL) {
            return "SUB_BRANCH";
        }
        return this == CHAPTER_SUMMARY_GENERATION ? "CHAPTER" : "MAIN_STAGE";
    }
}
