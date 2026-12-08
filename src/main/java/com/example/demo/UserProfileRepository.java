package com.example.demo;

import com.google.cloud.spring.data.datastore.repository.DatastoreRepository;

/**
 * Spring Data Cloud Datastore repository for {@link UserProfile} entities.
 */
public interface UserProfileRepository extends DatastoreRepository<UserProfile, String> {
}
