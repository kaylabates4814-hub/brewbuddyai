package com.example.demo;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.CoffeeRecommendationResponse;
import com.example.demo.dto.SaveDrinkRequest;
import com.example.demo.dto.SavedDrinkResponse;
import com.example.demo.service.SavedDrinkService;

import jakarta.validation.Valid;

/**
 * REST endpoints for saving, listing, favoriting, and deleting the authenticated user's coffee drinks.
 */
@RestController
@RequestMapping("/api/drinks")
public class SavedDrinkController {

	private final SavedDrinkRepository savedDrinkRepository;
	private final BackendService backendService;

	public SavedDrinkController(SavedDrinkRepository savedDrinkRepository, BackendService backendService) {
		this.savedDrinkRepository = savedDrinkRepository;
		this.backendService = backendService;
	}

	@GetMapping
	public ResponseEntity<List<SavedDrinkResponse>> listMyDrinks(Authentication authentication) {
		if (authentication == null || !authentication.isAuthenticated()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		List<SavedDrinkResponse> drinks = SavedDrinkService
				.getDrinksForUser(this.savedDrinkRepository, authentication.getName())
				.stream()
				.map(SavedDrinkResponse::from)
				.toList();
		return ResponseEntity.ok(drinks);
	}

	@PostMapping
	public ResponseEntity<SavedDrinkResponse> saveDrink(
			Authentication authentication,
			@Valid @RequestBody SaveDrinkRequest request) {
		if (authentication == null || !authentication.isAuthenticated()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		SavedDrink saved = SavedDrinkService.saveDrink(this.savedDrinkRepository, authentication.getName(), request);
		return ResponseEntity.status(HttpStatus.CREATED).body(SavedDrinkResponse.from(saved));
	}

	@PatchMapping("/{id}/favorite")
	public ResponseEntity<SavedDrinkResponse> toggleFavorite(
			Authentication authentication,
			@PathVariable String id) {
		if (authentication == null || !authentication.isAuthenticated()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		return SavedDrinkService.toggleFavorite(this.savedDrinkRepository, authentication.getName(), id)
				.map(SavedDrinkResponse::from)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@DeleteMapping("/{id}")
	public ResponseEntity<Void> deleteDrink(
			Authentication authentication,
			@PathVariable String id) {
		if (authentication == null || !authentication.isAuthenticated()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		boolean deleted = SavedDrinkService.deleteDrink(this.savedDrinkRepository, authentication.getName(), id);
		return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
	}

	@PostMapping("/surprise")
	public ResponseEntity<CoffeeRecommendationResponse> surpriseMe(Authentication authentication) {
		if (authentication == null || !authentication.isAuthenticated()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		List<SavedDrink> drinks = SavedDrinkService.getDrinksForUser(
				this.savedDrinkRepository, authentication.getName());
		CoffeeRecommendationResponse recommendation = this.backendService.generateSurpriseRecommendation(drinks);
		return ResponseEntity.ok(recommendation);
	}
}
