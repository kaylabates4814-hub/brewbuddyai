package com.example.demo.dto;

/**
 * Structured coffee order recommendation returned by BrewBuddy AI.
 */
public record CoffeeRecommendationResponse(
		String drinkName,
		String description,
		String cupSize,
		String temperature,
		String coffeeBase,
		String milkChoice,
		String espressoShots,
		String syrupPumps,
		String toppings,
		String estimatedCaffeine,
		String estimatedCalories,
		String estimatedPriceRange,
		String matchExplanation,
		String baristaOrderSentence,
		String estimateDisclaimer,
		String userPrompt,
		String summaryMarkdown) {
}
