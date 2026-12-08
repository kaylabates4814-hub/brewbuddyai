package com.example.demo.service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;

import com.example.demo.SavedDrink;
import com.example.demo.SavedDrinkRepository;
import com.example.demo.dto.SaveDrinkRequest;

/**
 * Business logic for managing saved coffee recommendations in Google Cloud Datastore,
 * scoped strictly to the authenticated user.
 */
public final class SavedDrinkService {

	private static final Logger logger = LoggerFactory.getLogger(SavedDrinkService.class);

	private static final Comparator<SavedDrink> NEWEST_FIRST = Comparator.comparing(
			SavedDrink::getCreatedAt,
			Comparator.nullsLast(Comparator.reverseOrder()));

	private SavedDrinkService() {
	}

	public static List<SavedDrink> getDrinksForUser(SavedDrinkRepository repository, String username) {
		if (!StringUtils.hasText(username)) {
			return List.of();
		}
		String ownerId = AuthService.normalizeUsername(username);
		List<SavedDrink> drinks = repository.findByOwnerId(ownerId);
		if (drinks == null || drinks.isEmpty()) {
			return List.of();
		}
		return drinks.stream()
				.sorted(NEWEST_FIRST)
				.toList();
	}

	public static SavedDrink saveDrink(SavedDrinkRepository repository, String username, SaveDrinkRequest request) {
		if (!StringUtils.hasText(username)) {
			throw new IllegalArgumentException("Authenticated username is required.");
		}
		String ownerId = AuthService.normalizeUsername(username);
		SavedDrink drink = new SavedDrink(
				UUID.randomUUID().toString(),
				ownerId,
				username.trim(),
				request.drinkName(),
				request.baristaOrderSentence(),
				request.description(),
				request.temperature(),
				request.coffeeBase(),
				request.cupSize(),
				request.milkChoice(),
				request.sweetnessLevel(),
				request.flavorPreference(),
				request.caffeinePreference(),
				request.budget(),
				false,
				Instant.now());

		SavedDrink saved = repository.save(drink);
		logger.info("Saved drink '{}' for user '{}'", saved.getDrinkName(), saved.getUsername());
		return saved;
	}

	public static Optional<SavedDrink> toggleFavorite(SavedDrinkRepository repository, String username, String drinkId) {
		Optional<SavedDrink> existing = findOwnedDrink(repository, username, drinkId);
		if (existing.isEmpty()) {
			return Optional.empty();
		}
		SavedDrink drink = existing.get();
		drink.setFavorite(!drink.isFavorite());
		return Optional.of(repository.save(drink));
	}

	public static boolean deleteDrink(SavedDrinkRepository repository, String username, String drinkId) {
		Optional<SavedDrink> existing = findOwnedDrink(repository, username, drinkId);
		if (existing.isEmpty()) {
			return false;
		}
		repository.deleteById(existing.get().getId());
		logger.info("Deleted saved drink '{}' for user '{}'", existing.get().getId(), username);
		return true;
	}

	private static Optional<SavedDrink> findOwnedDrink(SavedDrinkRepository repository, String username, String drinkId) {
		if (!StringUtils.hasText(username) || !StringUtils.hasText(drinkId)) {
			return Optional.empty();
		}
		String ownerId = AuthService.normalizeUsername(username);
		return repository.findById(drinkId)
				.filter(drink -> ownerId.equals(drink.getOwnerId()));
	}
}
