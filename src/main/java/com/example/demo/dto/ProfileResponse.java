package com.example.demo.dto;

import com.example.demo.UserProfile;

/**
 * Response payload representing a user's saved profile.
 */
public record ProfileResponse(
		String username,
		String firstName,
		String lastName,
		String email) {

	public static ProfileResponse from(UserProfile profile) {
		return new ProfileResponse(
				profile.getUsername(),
				profile.getFirstName(),
				profile.getLastName(),
				profile.getEmail());
	}
}
