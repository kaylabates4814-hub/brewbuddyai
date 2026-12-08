package com.example.demo;

import java.util.List;

import com.google.cloud.spring.data.datastore.repository.DatastoreRepository;

/**
 * Spring Data Cloud Datastore repository for {@link SavedDrink} entities.
 */
public interface SavedDrinkRepository extends DatastoreRepository<SavedDrink, String> {

	List<SavedDrink> findByOwnerId(String ownerId);
}
