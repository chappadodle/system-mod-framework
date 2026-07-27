package com.example.thesystem.classdef;

/** A class's biased starting range for one primary stat: roll uniformly within base*(1±variance). */
public record StatRange(double base, double variance) {
}
