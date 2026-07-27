package com.example.thesystem.requirement;

/** D&D-style dice roll: even failing every {@link Condition}, Luck buys a bypass chance. */
public record LuckBypass(boolean enabled, double luckThreshold) {
}
