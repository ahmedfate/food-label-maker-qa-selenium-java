package com.ahmedreda.flm.model;

import java.util.List;

public record Ingredient(long id, String query, String code, String name, String amount, String unit) {
    public static final List<Ingredient> FIXTURES = List.of(
        new Ingredient(1382, "wheat flour", "20080", "Wheat flour, whole-grain", "100", "g"),
        new Ingredient(4706, "milk", "1211", "Milk, whole, 3.25% milkfat, without added vitamin A and vitamin D", "50", "g"),
        new Ingredient(3056, "almonds", "12061", "Nuts, almonds", "25", "g")
    );
}
