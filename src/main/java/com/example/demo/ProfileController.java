package com.example.demo;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.ProfileRequest;
import com.example.demo.dto.ProfileResponse;
import com.example.demo.service.ProfileService;

import jakarta.validation.Valid;

/**
 * REST endpoints for reading and saving the authenticated user's profile.
 */
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

	private final ProfileService profileService;

	public ProfileController(ProfileService profileService) {
		this.profileService = profileService;
	}

	@GetMapping
	public ResponseEntity<ProfileResponse> getProfile(Authentication authentication) {
		if (authentication == null || !authentication.isAuthenticated()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		return this.profileService.getProfile(authentication.getName())
				.map(ProfileResponse::from)
				.map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.notFound().build());
	}

	@PutMapping
	public ResponseEntity<ProfileResponse> updateProfile(
			Authentication authentication,
			@Valid @RequestBody ProfileRequest request) {
		return saveProfileInternal(authentication, request);
	}

	@PostMapping
	public ResponseEntity<ProfileResponse> createOrUpdateProfile(
			Authentication authentication,
			@Valid @RequestBody ProfileRequest request) {
		return saveProfileInternal(authentication, request);
	}

	private ResponseEntity<ProfileResponse> saveProfileInternal(
			Authentication authentication,
			ProfileRequest request) {
		if (authentication == null || !authentication.isAuthenticated()) {
			return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
		}
		UserProfile saved = this.profileService.saveProfile(authentication.getName(), request);
		return ResponseEntity.ok(ProfileResponse.from(saved));
	}
}
