package com.example.demo;

import java.time.Instant;

import org.springframework.data.annotation.Id;

import com.google.cloud.spring.data.datastore.core.mapping.Entity;

/**
 * Persistent saved coffee recommendation entity stored in Google Cloud Datastore,
 * tied to the authenticated user's normalized username.
 */
@Entity(name = "SavedDrink")
public class SavedDrink {

	@Id
	private String id;

	private String ownerId;

	private String username;

	private String drinkName;

	private String baristaOrderSentence;

	private String description;

	private String temperature;

	private String coffeeBase;

	private String cupSize;

	private String milkChoice;

	private String sweetnessLevel;

	private String flavorPreference;

	private String caffeinePreference;

	private String budget;

	private boolean favorite;

	private Instant createdAt;

	public SavedDrink() {
	}

	public SavedDrink(
			String id,
			String ownerId,
			String username,
			String drinkName,
			String baristaOrderSentence,
			String description,
			String temperature,
			String coffeeBase,
			String cupSize,
			String milkChoice,
			String sweetnessLevel,
			String flavorPreference,
			String caffeinePreference,
			String budget,
			boolean favorite,
			Instant createdAt) {
		this.id = id;
		this.ownerId = ownerId;
		this.username = username;
		this.drinkName = drinkName;
		this.baristaOrderSentence = baristaOrderSentence;
		this.description = description;
		this.temperature = temperature;
		this.coffeeBase = coffeeBase;
		this.cupSize = cupSize;
		this.milkChoice = milkChoice;
		this.sweetnessLevel = sweetnessLevel;
		this.flavorPreference = flavorPreference;
		this.caffeinePreference = caffeinePreference;
		this.budget = budget;
		this.favorite = favorite;
		this.createdAt = createdAt;
	}

	public String getId() {
		return this.id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getOwnerId() {
		return this.ownerId;
	}

	public void setOwnerId(String ownerId) {
		this.ownerId = ownerId;
	}

	public String getUsername() {
		return this.username;
	}

	public void setUsername(String username) {
		this.username = username;
	}

	public String getDrinkName() {
		return this.drinkName;
	}

	public void setDrinkName(String drinkName) {
		this.drinkName = drinkName;
	}

	public String getBaristaOrderSentence() {
		return this.baristaOrderSentence;
	}

	public void setBaristaOrderSentence(String baristaOrderSentence) {
		this.baristaOrderSentence = baristaOrderSentence;
	}

	public String getDescription() {
		return this.description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getTemperature() {
		return this.temperature;
	}

	public void setTemperature(String temperature) {
		this.temperature = temperature;
	}

	public String getCoffeeBase() {
		return this.coffeeBase;
	}

	public void setCoffeeBase(String coffeeBase) {
		this.coffeeBase = coffeeBase;
	}

	public String getCupSize() {
		return this.cupSize;
	}

	public void setCupSize(String cupSize) {
		this.cupSize = cupSize;
	}

	public String getMilkChoice() {
		return this.milkChoice;
	}

	public void setMilkChoice(String milkChoice) {
		this.milkChoice = milkChoice;
	}

	public String getSweetnessLevel() {
		return this.sweetnessLevel;
	}

	public void setSweetnessLevel(String sweetnessLevel) {
		this.sweetnessLevel = sweetnessLevel;
	}

	public String getFlavorPreference() {
		return this.flavorPreference;
	}

	public void setFlavorPreference(String flavorPreference) {
		this.flavorPreference = flavorPreference;
	}

	public String getCaffeinePreference() {
		return this.caffeinePreference;
	}

	public void setCaffeinePreference(String caffeinePreference) {
		this.caffeinePreference = caffeinePreference;
	}

	public String getBudget() {
		return this.budget;
	}

	public void setBudget(String budget) {
		this.budget = budget;
	}

	public boolean isFavorite() {
		return this.favorite;
	}

	public void setFavorite(boolean favorite) {
		this.favorite = favorite;
	}

	public Instant getCreatedAt() {
		return this.createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}
}
