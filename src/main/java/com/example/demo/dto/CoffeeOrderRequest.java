package com.example.demo.dto;

import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Structured request payload for generating a personalized coffee order recommendation.
 */
public record CoffeeOrderRequest(
		@NotBlank(message = "Drink temperature is required")
		@Pattern(
				regexp = "^(Hot|Iced|Blended|Surprise Me)$",
				message = "Drink temperature must be Hot, Iced, Blended, or Surprise Me")
		String temperature,

		@NotBlank(message = "Coffee base is required")
		@Pattern(
				regexp = "^(Latte|Cappuccino|Americano|Cold Brew|Mocha|Espresso|Let AI Decide)$",
				message = "Coffee base must be Latte, Cappuccino, Americano, Cold Brew, Mocha, Espresso, or Let AI Decide")
		String coffeeBase,

		@NotBlank(message = "Cup size is required")
		@Pattern(
				regexp = "^(Small|Medium|Large)$",
				message = "Cup size must be Small, Medium, or Large")
		String cupSize,

		@NotBlank(message = "Milk preference is required")
		@Pattern(
				regexp = "^(Whole Milk|2% Milk|Skim Milk|Oat Milk|Almond Milk|Soy Milk|No Milk)$",
				message = "Milk preference must be Whole Milk, 2% Milk, Skim Milk, Oat Milk, Almond Milk, Soy Milk, or No Milk")
		String milkPreference,

		@NotBlank(message = "Sweetness level is required")
		@Pattern(
				regexp = "^(Unsweetened|Lightly Sweetened|Regular|Extra Sweet)$",
				message = "Sweetness level must be Unsweetened, Lightly Sweetened, Regular, or Extra Sweet")
		String sweetnessLevel,

		@NotBlank(message = "Flavor preference is required")
		@Pattern(
				regexp = "^(Vanilla|Caramel|Hazelnut|Chocolate|Cinnamon|Brown Sugar|No Added Flavor)$",
				message = "Flavor preference must be Vanilla, Caramel, Hazelnut, Chocolate, Cinnamon, Brown Sugar, or No Added Flavor")
		String flavorPreference,

		@NotBlank(message = "Caffeine preference is required")
		@Pattern(
				regexp = "^(Decaf|Low|Regular|Extra Caffeine)$",
				message = "Caffeine preference must be Decaf, Low, Regular, or Extra Caffeine")
		String caffeinePreference,

		@NotBlank(message = "Budget is required")
		@Pattern(
				regexp = "^(Under \\$4|\\$4[–-]\\$6|\\$6[–-]\\$8|No Preference)$",
				message = "Budget must be Under $4, $4–$6, $6–$8, or No Preference")
		String budget,

		@Size(max = 500, message = "Additional preferences must be 500 characters or fewer")
		String additionalPreferences,

		@Size(max = 10, message = "Excluded drinks list cannot exceed 10 items")
		List<@NotBlank(message = "Excluded drink name cannot be blank")
		@Size(max = 120, message = "Excluded drink name must be 120 characters or fewer") String> excludedDrinks) {

	public CoffeeOrderRequest {
		if (excludedDrinks != null) {
			excludedDrinks = List.copyOf(excludedDrinks);
		} else {
			excludedDrinks = List.of();
		}
	}

	@Override
	public List<String> excludedDrinks() {
		return List.copyOf(this.excludedDrinks);
	}
}
