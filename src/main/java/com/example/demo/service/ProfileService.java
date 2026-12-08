package com.example.demo.service;

import java.time.Instant;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.example.demo.UserProfile;
import com.example.demo.UserProfileRepository;
import com.example.demo.dto.ProfileRequest;

/**
 * Manages authenticated user profiles backed by Google Cloud Datastore.
 */
@Service
public class ProfileService {

	private static final Logger logger = LoggerFactory.getLogger(ProfileService.class);

	private final UserProfileRepository userProfileRepository;

	public ProfileService(UserProfileRepository userProfileRepository) {
		this.userProfileRepository = userProfileRepository;
	}

	/**
	 * Returns true if the given username already has a saved profile in Datastore.
	 */
	public boolean hasProfile(String username) {
		if (!StringUtils.hasText(username)) {
			return false;
		}
		return this.userProfileRepository.existsById(AuthService.normalizeUsername(username));
	}

	/**
	 * Fetches the saved profile for the given username, if one exists.
	 */
	public Optional<UserProfile> getProfile(String username) {
		if (!StringUtils.hasText(username)) {
			return Optional.empty();
		}
		return this.userProfileRepository.findById(AuthService.normalizeUsername(username));
	}

	/**
	 * Creates or updates the profile tied to the given authenticated username.
	 */
	public UserProfile saveProfile(String username, ProfileRequest request) {
		if (!StringUtils.hasText(username)) {
			throw new IllegalArgumentException("Authenticated username is required.");
		}
		String normalizedId = AuthService.normalizeUsername(username);
		UserProfile profile = new UserProfile(
				normalizedId,
				username.trim(),
				request.firstName(),
				request.lastName(),
				request.email(),
				Instant.now());

		UserProfile saved = this.userProfileRepository.save(profile);
		logger.info("Saved profile for user '{}'", saved.getUsername());
		return saved;
	}
}
