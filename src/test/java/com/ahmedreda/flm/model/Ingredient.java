package com.ahmedreda.flm.model;

import java.util.List;

/**
 * One food fixture: source ID, search text/code, exact result name, amount and unit.
 * Change test foods/quantities here. IDs identify rows; codes identify search results.
 * These are public test data, never account credentials.
 */
public record Ingredient(long id, String query, String code, String name, String amount, String unit) {
    public static final Ingredient WHEAT_FLOUR = new Ingredient(
        1382, "wheat flour", "20080", "Wheat flour, whole-grain", "100", "g");

    public static final Ingredient WHOLE_MILK = new Ingredient(
        4706, "milk", "1211", "Milk, whole, 3.25% milkfat, without added vitamin A and vitamin D", "50", "g");

    public static final Ingredient ALMONDS = new Ingredient(
        3056, "almonds", "12061", "Nuts, almonds", "25", "g");

    // The post-popup edit uses a different amount to prove save/reload persistence.
    public static final String EDITED_ALMOND_AMOUNT = "26";

    // Order matters: the free-demo prompt is expected when the third food is added.
    public static final List<Ingredient> FIXTURES = List.of(WHEAT_FLOUR, WHOLE_MILK, ALMONDS);

    /** Return true only for a food ID included in this suite. */
    public static boolean isKnownFixture(long ingredientId) {
        for (Ingredient fixture : FIXTURES) {
            if (fixture.id() == ingredientId) {
                return true;
            }
        }
        return false;
    }
}
