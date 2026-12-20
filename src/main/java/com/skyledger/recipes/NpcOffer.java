package com.skyledger.recipes;

/**
 * An NPC that sells an item for coins.
 *
 * @param npc          the NPC's name as the recipe data gives it
 * @param coinsPerUnit price of one item (shop price divided by the number of items received)
 */
public record NpcOffer(String npc, double coinsPerUnit) {
}
