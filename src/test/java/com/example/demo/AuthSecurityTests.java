package com.example.demo;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.demo.config.SecurityConfig;
import com.example.demo.config.WebConfig;
import com.example.demo.dto.CoffeeRecommendationResponse;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.exception.DuplicateUsernameException;
import com.example.demo.exception.GlobalExceptionHandler;
import com.example.demo.service.AuthService;
import com.example.demo.service.ProfileService;

import jakarta.servlet.http.Cookie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = { AuthController.class, AiController.class, ProfileController.class, SavedDrinkController.class })
@Import({ SecurityConfig.class, WebConfig.class, AuthService.class, ProfileService.class, GlobalExceptionHandler.class })
class AuthSecurityTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private UserAccountRepository userAccountRepository;

	@MockitoBean
	private UserProfileRepository userProfileRepository;

	@MockitoBean
	private SavedDrinkRepository savedDrinkRepository;

	@MockitoBean
	private BackendService backendService;

	private Cookie fetchXsrfCookie() throws Exception {
		MvcResult result = mockMvc.perform(get("/login.html"))
				.andExpect(status().isOk())
				.andReturn();
		Cookie xsrfCookie = result.getResponse().getCookie("XSRF-TOKEN");
		assertThat(xsrfCookie).isNotNull();
		return xsrfCookie;
	}

	// =========================================================================
	// Unauthenticated Access Protection & Public Routes
	// =========================================================================

	@Test
	void unauthenticatedUsersAreRedirectedToLoginPage() throws Exception {
		mockMvc.perform(get("/"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/index.html"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/profile.html"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/profile"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/api/profile"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/mydrinks.html"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/mydrinks"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/api/drinks"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/ai/users"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(get("/api/auth/me"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void unauthenticatedBackendPostIsRejected() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/ai/coffee")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "temperature": "Iced",
						  "coffeeBase": "Latte",
						  "cupSize": "Medium",
						  "milkPreference": "Oat Milk",
						  "sweetnessLevel": "Regular",
						  "flavorPreference": "Vanilla",
						  "caffeinePreference": "Regular",
						  "budget": "$4–$6"
						}
						"""))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void loginRegisterAndStaticAuthAssetsArePublic() throws Exception {
		mockMvc.perform(get("/login.html"))
				.andExpect(status().isOk())
				.andExpect(cookie().exists("XSRF-TOKEN"));

		mockMvc.perform(get("/login"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/register.html"))
				.andExpect(status().isOk())
				.andExpect(cookie().exists("XSRF-TOKEN"));

		mockMvc.perform(get("/register"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/css/styles.css"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/js/auth.js"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/auth/csrf"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.token").isNotEmpty());
	}

	// =========================================================================
	// Registration & BCrypt Storage Tests
	// =========================================================================

	@Test
	void registerStoresUsernameAndBCryptHashedPasswordInDatastore() throws Exception {
		when(userAccountRepository.existsById("espressofan")).thenReturn(false);
		when(userAccountRepository.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/auth/register")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "EspressoFan",
						  "password": "mySecretPassword123"
						}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.username").value("EspressoFan"))
				.andExpect(jsonPath("$.message").value("Account created successfully."));

		ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
		verify(userAccountRepository).save(captor.capture());

		UserAccount saved = captor.getValue();
		assertThat(saved.getId()).isEqualTo("espressofan");
		assertThat(saved.getUsername()).isEqualTo("EspressoFan");
		assertThat(saved.getPasswordHash()).isNotEqualTo("mySecretPassword123");
		assertThat(saved.getPasswordHash()).startsWith("$2");
		assertThat(passwordEncoder.matches("mySecretPassword123", saved.getPasswordHash())).isTrue();
		assertThat(saved.getRole()).isEqualTo("ROLE_USER");
	}

	@Test
	void registerRejectsDuplicateUsernameWithConflictError() throws Exception {
		when(userAccountRepository.existsById("coffeelover")).thenReturn(true);

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/auth/register")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "CoffeeLover",
						  "password": "password123"
						}
						"""))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Username Already Exists"))
				.andExpect(jsonPath("$.detail").value("Username 'CoffeeLover' is already taken. Please choose another username."));
	}

	@Test
	void registerRejectsInvalidInput() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/auth/register")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "ab",
						  "password": "123"
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));
	}

	// =========================================================================
	// Login, Authenticated Access & Logout Tests
	// =========================================================================

	@Test
	void formLoginSucceedsWithValidCredentials() throws Exception {
		String encoded = passwordEncoder.encode("lattePass99");
		UserAccount stored = new UserAccount("barista", "Barista", encoded, "ROLE_USER", Instant.now());
		when(userAccountRepository.findById("barista")).thenReturn(Optional.of(stored));
		when(userProfileRepository.existsById("barista")).thenReturn(true);

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "Barista")
				.param("password", "lattePass99"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/"))
				.andExpect(authenticated().withUsername("Barista"));
	}

	@Test
	void formLoginFailsWithIncorrectPassword() throws Exception {
		String encoded = passwordEncoder.encode("correctPassword");
		UserAccount stored = new UserAccount("barista", "Barista", encoded, "ROLE_USER", Instant.now());
		when(userAccountRepository.findById("barista")).thenReturn(Optional.of(stored));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "Barista")
				.param("password", "wrongPassword"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html?error=true"))
				.andExpect(unauthenticated());
	}

	@Test
	void formLoginFailsWhenUsernameDoesNotExist() throws Exception {
		when(userAccountRepository.findById("unknown")).thenReturn(Optional.empty());

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "unknown")
				.param("password", "anyPassword"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html?error=true"))
				.andExpect(unauthenticated());
	}

	@Test
	void authenticatedUserCanAccessProtectedPagesAndEndpoints() throws Exception {
		when(backendService.getAllUsers()).thenReturn(List.of(new User("Jane", "Doe")));
		when(backendService.generateCoffeeRecommendation(any()))
				.thenReturn(new CoffeeRecommendationResponse(
						"Velvet Vanilla Oat Latte",
						"Smooth iced oat milk latte with light vanilla.",
						"Medium",
						"Iced",
						"Latte",
						"Oat Milk",
						"2 shots",
						"2 pumps vanilla",
						"Cinnamon dust",
						"~150 mg (estimated)",
						"~180 kcal (estimated)",
						"~$4.75–$5.75 (estimated)",
						"Matches your iced oat milk latte preference within budget.",
						"Hi! Could I please get a medium iced oat milk latte with two pumps of vanilla and a dusting of cinnamon?",
						"Calories, caffeine, and prices are approximate estimates.",
						"Preferences",
						"### Velvet Vanilla Oat Latte"));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(get("/").with(user("Barista")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/profile.html").with(user("Barista")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/profile").with(user("Barista")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/mydrinks.html").with(user("Barista")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/mydrinks").with(user("Barista")))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/auth/me").with(user("Barista")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Barista"));

		mockMvc.perform(get("/ai/users").with(user("Barista")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].firstName").value("Jane"));

		mockMvc.perform(post("/ai/coffee")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "temperature": "Iced",
						  "coffeeBase": "Latte",
						  "cupSize": "Medium",
						  "milkPreference": "Oat Milk",
						  "sweetnessLevel": "Regular",
						  "flavorPreference": "Vanilla",
						  "caffeinePreference": "Regular",
						  "budget": "$4–$6"
						}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.drinkName").value("Velvet Vanilla Oat Latte"));
	}

	@Test
	void logoutInvalidatesSessionAndRedirectsToLogin() throws Exception {
		String encoded = passwordEncoder.encode("lattePass99");
		UserAccount stored = new UserAccount("barista", "Barista", encoded, "ROLE_USER", Instant.now());
		when(userAccountRepository.findById("barista")).thenReturn(Optional.of(stored));
		when(userProfileRepository.existsById("barista")).thenReturn(true);

		Cookie xsrfCookie = fetchXsrfCookie();

		MvcResult loginResult = mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "Barista")
				.param("password", "lattePass99"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/"))
				.andReturn();

		MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
		assertThat(session).isNotNull();

		// Note: CsrfAuthenticationStrategy rotates the CSRF token on login; fetch current cookie if rotated
		Cookie postLoginXsrf = loginResult.getResponse().getCookie("XSRF-TOKEN");
		Cookie activeXsrf = (postLoginXsrf != null && !postLoginXsrf.getValue().isEmpty())
				? postLoginXsrf
				: fetchXsrfCookie();

		mockMvc.perform(post("/logout")
				.session(session)
				.cookie(activeXsrf)
				.param("_csrf", activeXsrf.getValue()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html?logout=true"))
				.andExpect(unauthenticated());

		assertThat(session.isInvalid()).isTrue();
	}

	// =========================================================================
	// AuthService Unit Tests
	// =========================================================================

	@Test
	void authServiceThrowsOnDuplicateAndLoadsUserDetails() {
		UserAccountRepository repo = mock(UserAccountRepository.class);
		PasswordEncoder encoder = new BCryptPasswordEncoder();
		AuthService service = new AuthService(repo, encoder);

		when(repo.existsById("roaster")).thenReturn(false);
		when(repo.save(any(UserAccount.class))).thenAnswer(inv -> inv.getArgument(0));

		UserAccount created = service.registerUser(new RegisterRequest("Roaster", "strongPass1"));
		assertThat(created.getUsername()).isEqualTo("Roaster");
		assertThat(encoder.matches("strongPass1", created.getPasswordHash())).isTrue();

		when(repo.existsById("roaster")).thenReturn(true);
		assertThatThrownBy(() -> service.registerUser(new RegisterRequest("roaster", "strongPass1")))
				.isInstanceOf(DuplicateUsernameException.class)
				.hasMessageContaining("already taken");

		when(repo.findById("roaster")).thenReturn(Optional.of(created));
		UserDetails details = service.loadUserByUsername("ROASTER");
		assertThat(details.getUsername()).isEqualTo("Roaster");
		assertThat(details.getPassword()).isEqualTo(created.getPasswordHash());

		assertThatThrownBy(() -> service.loadUserByUsername("   "))
				.isInstanceOf(UsernameNotFoundException.class);
	}

	// =========================================================================
	// Profile Endpoint & Post-Login Redirect Tests
	// =========================================================================

	@Test
	void formLoginRedirectsToProfileWhenNoSavedProfileExists() throws Exception {
		String encoded = passwordEncoder.encode("lattePass99");
		UserAccount stored = new UserAccount("barista", "Barista", encoded, "ROLE_USER", Instant.now());
		when(userAccountRepository.findById("barista")).thenReturn(Optional.of(stored));
		when(userProfileRepository.existsById("barista")).thenReturn(false);

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/login")
				.cookie(xsrfCookie)
				.param("_csrf", xsrfCookie.getValue())
				.param("username", "Barista")
				.param("password", "lattePass99"))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/profile.html"))
				.andExpect(authenticated().withUsername("Barista"));
	}

	@Test
	void unauthenticatedProfileWriteIsRejected() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(put("/api/profile")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "Jane",
						  "lastName": "Doe",
						  "email": "jane@example.com"
						}
						"""))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void getProfileReturnsNotFoundWhenNoProfileExists() throws Exception {
		when(userProfileRepository.findById("barista")).thenReturn(Optional.empty());

		mockMvc.perform(get("/api/profile").with(user("Barista")))
				.andExpect(status().isNotFound());
	}

	@Test
	void getProfileReturnsSavedProfileForAuthenticatedUser() throws Exception {
		UserProfile stored = new UserProfile(
				"barista", "Barista", "Jane", "Doe", "jane@example.com", Instant.now());
		when(userProfileRepository.findById("barista")).thenReturn(Optional.of(stored));

		mockMvc.perform(get("/api/profile").with(user("Barista")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Barista"))
				.andExpect(jsonPath("$.firstName").value("Jane"))
				.andExpect(jsonPath("$.lastName").value("Doe"))
				.andExpect(jsonPath("$.email").value("jane@example.com"));
	}

	@Test
	void saveProfileStoresTrimmedFieldsTiedToAuthenticatedUsername() throws Exception {
		when(userProfileRepository.save(any(UserProfile.class))).thenAnswer(inv -> inv.getArgument(0));
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(put("/api/profile")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "  Jane  ",
						  "lastName": "  Doe  ",
						  "email": "  jane.doe@example.com  "
						}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.username").value("Barista"))
				.andExpect(jsonPath("$.firstName").value("Jane"))
				.andExpect(jsonPath("$.lastName").value("Doe"))
				.andExpect(jsonPath("$.email").value("jane.doe@example.com"));

		ArgumentCaptor<UserProfile> captor = ArgumentCaptor.forClass(UserProfile.class);
		verify(userProfileRepository).save(captor.capture());

		UserProfile saved = captor.getValue();
		assertThat(saved.getId()).isEqualTo("barista");
		assertThat(saved.getUsername()).isEqualTo("Barista");
		assertThat(saved.getFirstName()).isEqualTo("Jane");
		assertThat(saved.getLastName()).isEqualTo("Doe");
		assertThat(saved.getEmail()).isEqualTo("jane.doe@example.com");
	}

	@Test
	void saveProfileRequiresCsrfToken() throws Exception {
		mockMvc.perform(put("/api/profile")
				.with(user("Barista"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "Jane",
						  "lastName": "Doe",
						  "email": "jane@example.com"
						}
						"""))
				.andExpect(status().isForbidden());
	}

	@Test
	void saveProfileRejectsBlankFieldsAndInvalidEmail() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(put("/api/profile")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "   ",
						  "lastName": "",
						  "email": ""
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));

		mockMvc.perform(post("/api/profile")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "Jane",
						  "lastName": "Doe",
						  "email": "not-an-email"
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"))
				.andExpect(jsonPath("$.detail").value("email: Please enter a valid email address"));
	}

	// =========================================================================
	// Saved Drinks Endpoint & Ownership Security Tests
	// =========================================================================

	@Test
	void unauthenticatedSavedDrinkMutationsAreRejected() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/drinks")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "drinkName": "Oat Latte",
						  "baristaOrderSentence": "One medium iced oat latte please."
						}
						"""))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(patch("/api/drinks/drink-1/favorite")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(delete("/api/drinks/drink-1")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));
	}

	@Test
	void saveDrinkStoresRecommendationAndPreferencesTiedToAuthenticatedUser() throws Exception {
		when(savedDrinkRepository.save(any(SavedDrink.class))).thenAnswer(inv -> inv.getArgument(0));
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/drinks")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "drinkName": "Spiced Brown Sugar Oat Latte",
						  "baristaOrderSentence": "May I please have a medium iced oat milk latte with brown sugar syrup?",
						  "description": "Creamy oat milk with espresso and brown sugar.",
						  "temperature": "Iced",
						  "coffeeBase": "Latte",
						  "cupSize": "Medium",
						  "milkChoice": "Oat Milk",
						  "sweetnessLevel": "Lightly Sweetened",
						  "flavorPreference": "Brown Sugar",
						  "caffeinePreference": "Regular",
						  "budget": "$4–$6"
						}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.username").value("Barista"))
				.andExpect(jsonPath("$.drinkName").value("Spiced Brown Sugar Oat Latte"))
				.andExpect(jsonPath("$.favorite").value(false))
				.andExpect(jsonPath("$.createdAt").isNotEmpty());

		ArgumentCaptor<SavedDrink> captor = ArgumentCaptor.forClass(SavedDrink.class);
		verify(savedDrinkRepository).save(captor.capture());

		SavedDrink saved = captor.getValue();
		assertThat(saved.getOwnerId()).isEqualTo("barista");
		assertThat(saved.getUsername()).isEqualTo("Barista");
		assertThat(saved.getCoffeeBase()).isEqualTo("Latte");
		assertThat(saved.getMilkChoice()).isEqualTo("Oat Milk");
		assertThat(saved.isFavorite()).isFalse();
		assertThat(saved.getCreatedAt()).isNotNull();
	}

	@Test
	void saveDrinkRequiresCsrfAndValidatesRequiredFields() throws Exception {
		mockMvc.perform(post("/api/drinks")
				.with(user("Barista"))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "drinkName": "Oat Latte",
						  "baristaOrderSentence": "Medium oat latte please."
						}
						"""))
				.andExpect(status().isForbidden());

		Cookie xsrfCookie = fetchXsrfCookie();
		mockMvc.perform(post("/api/drinks")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "drinkName": "   ",
						  "baristaOrderSentence": ""
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));
	}

	@Test
	void listMyDrinksReturnsOnlyUsersOwnDrinksNewestFirst() throws Exception {
		Instant older = Instant.parse("2026-12-08T10:00:00Z");
		Instant newer = Instant.parse("2026-12-08T12:00:00Z");

		SavedDrink firstSaved = new SavedDrink(
				"d1", "barista", "Barista", "Morning Americano", "Small hot Americano.",
				null, "Hot", "Americano", "Small", "No Milk", "Unsweetened",
				"No Added Flavor", "Regular", "Under $4", false, older);
		SavedDrink secondSaved = new SavedDrink(
				"d2", "barista", "Barista", "Afternoon Oat Latte", "Medium iced oat latte.",
				null, "Iced", "Latte", "Medium", "Oat Milk", "Regular",
				"Vanilla", "Regular", "$4–$6", true, newer);

		when(savedDrinkRepository.findByOwnerId("barista")).thenReturn(List.of(firstSaved, secondSaved));

		mockMvc.perform(get("/api/drinks").with(user("Barista")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].id").value("d2"))
				.andExpect(jsonPath("$[0].drinkName").value("Afternoon Oat Latte"))
				.andExpect(jsonPath("$[0].favorite").value(true))
				.andExpect(jsonPath("$[1].id").value("d1"))
				.andExpect(jsonPath("$[1].drinkName").value("Morning Americano"));

		verify(savedDrinkRepository).findByOwnerId("barista");
	}

	@Test
	void toggleFavoriteUpdatesOwnDrinkAndRejectsOtherUsersDrink() throws Exception {
		SavedDrink ownDrink = new SavedDrink(
				"d1", "barista", "Barista", "Oat Latte", "Medium oat latte.",
				null, "Iced", "Latte", "Medium", "Oat Milk", "Regular",
				"Vanilla", "Regular", "$4–$6", false, Instant.now());
		SavedDrink otherUsersDrink = new SavedDrink(
				"d2", "otheruser", "OtherUser", "Mocha", "Large mocha.",
				null, "Hot", "Mocha", "Large", "Whole Milk", "Extra Sweet",
				"Chocolate", "Regular", "$6–$8", false, Instant.now());

		when(savedDrinkRepository.findById("d1")).thenReturn(Optional.of(ownDrink));
		when(savedDrinkRepository.findById("d2")).thenReturn(Optional.of(otherUsersDrink));
		when(savedDrinkRepository.save(any(SavedDrink.class))).thenAnswer(inv -> inv.getArgument(0));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(patch("/api/drinks/d1/favorite")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value("d1"))
				.andExpect(jsonPath("$.favorite").value(true));

		mockMvc.perform(patch("/api/drinks/d2/favorite")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue()))
				.andExpect(status().isNotFound());
	}

	@Test
	void deleteDrinkRemovesOwnDrinkAndRejectsOtherUsersDrink() throws Exception {
		SavedDrink ownDrink = new SavedDrink(
				"d1", "barista", "Barista", "Oat Latte", "Medium oat latte.",
				null, "Iced", "Latte", "Medium", "Oat Milk", "Regular",
				"Vanilla", "Regular", "$4–$6", false, Instant.now());
		SavedDrink otherUsersDrink = new SavedDrink(
				"d2", "otheruser", "OtherUser", "Mocha", "Large mocha.",
				null, "Hot", "Mocha", "Large", "Whole Milk", "Extra Sweet",
				"Chocolate", "Regular", "$6–$8", false, Instant.now());

		when(savedDrinkRepository.findById("d1")).thenReturn(Optional.of(ownDrink));
		when(savedDrinkRepository.findById("d2")).thenReturn(Optional.of(otherUsersDrink));

		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(delete("/api/drinks/d1")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue()))
				.andExpect(status().isNoContent());

		verify(savedDrinkRepository).deleteById("d1");

		mockMvc.perform(delete("/api/drinks/d2")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue()))
				.andExpect(status().isNotFound());

		verify(savedDrinkRepository, never()).deleteById("d2");
	}

	@Test
	void surpriseMeRequiresAuthAndCsrfAndReturnsRecommendation() throws Exception {
		Cookie xsrfCookie = fetchXsrfCookie();

		mockMvc.perform(post("/api/drinks/surprise")
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue()))
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login.html"));

		mockMvc.perform(post("/api/drinks/surprise")
				.with(user("Barista")))
				.andExpect(status().isForbidden());

		SavedDrink saved = new SavedDrink(
				"d1", "barista", "Barista", "Caramel Oat Latte", "Medium iced caramel oat latte.",
				null, "Iced", "Latte", "Medium", "Oat Milk", "Lightly Sweetened",
				"Caramel", "Regular", "$4–$6", true, Instant.now());
		when(savedDrinkRepository.findByOwnerId("barista")).thenReturn(List.of(saved));
		when(backendService.generateSurpriseRecommendation(List.of(saved)))
				.thenReturn(new CoffeeRecommendationResponse(
						"Toasted Hazelnut Oat Cortado",
						"Rich espresso balanced with velvety steamed oat milk and toasted hazelnut.",
						"Small", "Hot", "Espresso", "Oat Milk",
						"2 shots", "1 pump hazelnut", "None",
						"~130 mg (estimated)", "~110 kcal (estimated)", "~$4.25–$5.00 (estimated)",
						"Inspired by your favorited oat milk latte.",
						"May I please have a small hot oat milk cortado with one pump of hazelnut?",
						"Calories, caffeine, and prices are approximate estimates.",
						"Surprise recommendation", "### Toasted Hazelnut Oat Cortado"));

		mockMvc.perform(post("/api/drinks/surprise")
				.with(user("Barista"))
				.cookie(xsrfCookie)
				.header("X-XSRF-TOKEN", xsrfCookie.getValue()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.drinkName").value("Toasted Hazelnut Oat Cortado"))
				.andExpect(jsonPath("$.baristaOrderSentence").value(
						"May I please have a small hot oat milk cortado with one pump of hazelnut?"));
	}
}
