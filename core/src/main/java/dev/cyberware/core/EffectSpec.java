package dev.cyberware.core;

/** Statuseffekt: Dauer in Ticks, Verstärkung ab 0. */
public record EffectSpec(EffectKey key, int ticks, int amplifier) { }
