package com.example.thesystem.requirement;

/** One alternate qualifying condition: {@code statName} ("level" or a {@code PrimaryStat} key) >= min. */
public record Condition(String statName, double min) {
}
