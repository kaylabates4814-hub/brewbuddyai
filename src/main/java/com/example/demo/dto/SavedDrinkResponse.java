package com.example.demo.dto;

import java.time.Instant;

import com.example.demo.SavedDrink;

/**
 * Response payload representing a saved coffee drink in the user's collection.
 */
public record SavedDrinkResponse(
		String id,
		String username,
		String drinkName,
		String baristaOrderSentence,
		String description,
		String temperature,
		String coffeeBase,
		String cupSize,
		String milkChoice,
		String sweetnessLevel,
		String flavorPreference,
		String caffeinePreference,
		String budget,
		boolean favorite,
		Instant createdAt) {

	public static SavedDrinkResponse from(SavedDrink drink) {
		return new SavedDrinkResponse(
				drink.getId(),
				drink.getUsername(),
				drink.getDrinkName(),
				drink.getBaristaOrderSentence(),
				drink.getDescription(),
				drink.getTemperature(),
				drink.getCoffeeBase(),
				drink.getCupSize(),
				drink.getMilkChoice(),
				drink.getSweetnessLevel(),
				drink.getFlavorPreference(),
				drink.getCaffeinePreference(),
				drink.getBudget(),
				drink.isFavorite(),
				drink.getCreatedAt());
	}
}
