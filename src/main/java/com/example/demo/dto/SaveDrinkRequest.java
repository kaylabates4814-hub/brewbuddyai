package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload for saving a recommended coffee drink to the authenticated user's collection.
 */
public record SaveDrinkRequest(
		@NotBlank(message = "Drink name is required")
		@Size(max = 150, message = "Drink name must not exceed 150 characters")
		String drinkName,

		@NotBlank(message = "Barista order sentence is required")
		@Size(max = 1000, message = "Barista order sentence must not exceed 1000 characters")
		String baristaOrderSentence,

		@Size(max = 500, message = "Description must not exceed 500 characters")
		String description,

		@Size(max = 60) String temperature,
		@Size(max = 60) String coffeeBase,
		@Size(max = 60) String cupSize,
		@Size(max = 60) String milkChoice,
		@Size(max = 60) String sweetnessLevel,
		@Size(max = 60) String flavorPreference,
		@Size(max = 60) String caffeinePreference,
		@Size(max = 60) String budget) {

	public SaveDrinkRequest {
		drinkName = trimOrNull(drinkName);
		baristaOrderSentence = trimOrNull(baristaOrderSentence);
		description = trimOrNull(description);
		temperature = trimOrNull(temperature);
		coffeeBase = trimOrNull(coffeeBase);
		cupSize = trimOrNull(cupSize);
		milkChoice = trimOrNull(milkChoice);
		sweetnessLevel = trimOrNull(sweetnessLevel);
		flavorPreference = trimOrNull(flavorPreference);
		caffeinePreference = trimOrNull(caffeinePreference);
		budget = trimOrNull(budget);
	}

	private static String trimOrNull(String value) {
		return value != null ? value.trim() : null;
	}
}
