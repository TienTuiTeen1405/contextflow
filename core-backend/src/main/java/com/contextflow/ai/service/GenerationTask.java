package com.contextflow.ai.service;

public enum GenerationTask {
    SUB_BRANCH_CHERRY_PICK_CONDENSE,
    SUB_BRANCH_CONDENSE_ALL,
    CHAPTER_TOPIC_DETECTION,
    CHAPTER_SUMMARY_GENERATION;

    public boolean isCondense() {
        return this == SUB_BRANCH_CHERRY_PICK_CONDENSE || this == SUB_BRANCH_CONDENSE_ALL;
    }

    public String scope() {
        if (isCondense()) return "SUB_BRANCH";
        return this == CHAPTER_TOPIC_DETECTION ? "MAIN_STAGE" : "CHAPTER";
    }
}
