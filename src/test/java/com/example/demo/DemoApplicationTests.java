package com.example.demo;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.example.demo.dto.AiResponse;
import com.example.demo.dto.ChatMessage;
import com.example.demo.dto.ChatRequest;
import com.example.demo.dto.CoffeeOrderRequest;
import com.example.demo.dto.CoffeeRecommendationResponse;
import com.example.demo.exception.GlobalExceptionHandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DemoApplicationTests {

	private static final String SAMPLE_COFFEE_JSON = """
			{
			  "drinkName": "Spiced Brown Sugar Oat Latte",
			  "description": "Creamy oat milk paired with rich espresso and warm brown sugar cinnamon notes.",
			  "cupSize": "Medium",
			  "temperature": "Iced",
			  "coffeeBase": "Latte",
			  "milkChoice": "Oat Milk",
			  "espressoShots": "2 shots of espresso",
			  "syrupPumps": "2 pumps brown sugar syrup",
			  "toppings": "Light cinnamon dusting",
			  "estimatedCaffeine": "~150 mg",
			  "estimatedCalories": "~185 kcal",
			  "estimatedPriceRange": "~$4.75–$5.75",
			  "matchExplanation": "Crafted iced with dairy-free oat milk, warm brown sugar flavor, and moderate sweetness in the $4–$6 range.",
			  "baristaOrderSentence": "Hi! May I please have a medium iced oat milk latte with two pumps of brown sugar syrup and a light dusting of cinnamon?"
			}
			""";

	private ChatModel chatModel;
	private UserRepository userRepository;
	private BackendService backendService;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		chatModel = Mockito.mock(ChatModel.class);
		userRepository = Mockito.mock(UserRepository.class);
		backendService = new BackendService(chatModel, userRepository, "gemini-3.8-flash");

		AiController controller = new AiController(backendService);
		mockMvc = MockMvcBuilders.standaloneSetup(controller)
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	private CoffeeOrderRequest sampleOrderRequest() {
		return new CoffeeOrderRequest(
				"Iced",
				"Latte",
				"Medium",
				"Oat Milk",
				"Lightly Sweetened",
				"Brown Sugar",
				"Regular",
				"$4–$6",
				"Dairy-free, light ice",
				List.of());
	}

	// =========================================================================
	// BackendService Coffee Recommendation Tests
	// =========================================================================

	@Test
	void generateCoffeeRecommendationParsesStructuredJsonAndLabelsEstimates() {
		Usage usage = mock(Usage.class);
		when(usage.getPromptTokens()).thenReturn(20);
		when(usage.getCompletionTokens()).thenReturn(45);
		when(usage.getTotalTokens()).thenReturn(65);
		ChatResponseMetadata metadata = ChatResponseMetadata.builder().usage(usage).build();

		ChatResponse mockResponse = new ChatResponse(
				List.of(new Generation(new AssistantMessage(SAMPLE_COFFEE_JSON))),
				metadata);
		when(chatModel.call(any(Prompt.class))).thenReturn(mockResponse);

		CoffeeRecommendationResponse result = backendService.generateCoffeeRecommendation(sampleOrderRequest());

		assertThat(result.drinkName()).isEqualTo("Spiced Brown Sugar Oat Latte");
		assertThat(result.cupSize()).isEqualTo("Medium");
		assertThat(result.temperature()).isEqualTo("Iced");
		assertThat(result.coffeeBase()).isEqualTo("Latte");
		assertThat(result.milkChoice()).isEqualTo("Oat Milk");
		assertThat(result.espressoShots()).isEqualTo("2 shots of espresso");
		assertThat(result.syrupPumps()).isEqualTo("2 pumps brown sugar syrup");
		assertThat(result.toppings()).isEqualTo("Light cinnamon dusting");
		assertThat(result.estimatedCaffeine()).contains("~150 mg").contains("estimated");
		assertThat(result.estimatedCalories()).contains("~185 kcal").contains("estimated");
		assertThat(result.estimatedPriceRange()).contains("~$4.75–$5.75").contains("estimated");
		assertThat(result.baristaOrderSentence()).contains("medium iced oat milk latte");
		assertThat(result.estimateDisclaimer()).contains("approximate estimates");

		ArgumentCaptor<Prompt> promptCaptor = ArgumentCaptor.forClass(Prompt.class);
		verify(chatModel).call(promptCaptor.capture());

		List<Message> sentMessages = promptCaptor.getValue().getInstructions();
		assertThat(sentMessages).hasSize(2);
		assertThat(sentMessages.get(0)).isInstanceOf(SystemMessage.class);
		assertThat(sentMessages.get(0).getText()).contains("BrewBuddy AI");
		assertThat(sentMessages.get(1).getText())
				.contains("Iced")
				.contains("Latte")
				.contains("Oat Milk")
				.contains("Brown Sugar")
				.contains("Dairy-free, light ice");
	}

	@Test
	void generateCoffeeRecommendationIncludesExcludedDrinksForGenerateAnotherOrder() {
		ChatResponse mockResponse = new ChatResponse(
				List.of(new Generation(new AssistantMessage(SAMPLE_COFFEE_JSON))));
		when(chatModel.call(any(Prompt.class))).thenReturn(mockResponse);

		CoffeeOrderRequest repeatRequest = new CoffeeOrderRequest(
				"Surprise Me",
				"Let AI Decide",
				"Large",
				"Almond Milk",
				"Regular",
				"Caramel",
				"Extra Caffeine",
				"No Preference",
				"",
				List.of("Caramel Cloud Macchiato", "Toasted Almond Cold Brew"));

		backendService.generateCoffeeRecommendation(repeatRequest);

		ArgumentCaptor<Prompt> promptCaptor = ArgumentCaptor.forClass(Prompt.class);
		verify(chatModel).call(promptCaptor.capture());

		String userText = promptCaptor.getValue().getInstructions().get(1).getText();
		assertThat(userText)
				.contains("Surprise Me")
				.contains("Let AI Decide")
				.contains("Caramel Cloud Macchiato, Toasted Almond Cold Brew");
	}

	@Test
	void generateCoffeeRecommendationHandlesNullOrEmptyModelResponses() {
		assertThatThrownBy(() -> backendService.generateCoffeeRecommendation(null))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("cannot be null");

		when(chatModel.call(any(Prompt.class))).thenReturn(null);
		assertThatThrownBy(() -> backendService.generateCoffeeRecommendation(sampleOrderRequest()))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("empty response");

		ChatResponse emptyResultResponse = mock(ChatResponse.class);
		when(emptyResultResponse.getResult()).thenReturn(null);
		when(chatModel.call(any(Prompt.class))).thenReturn(emptyResultResponse);
		assertThatThrownBy(() -> backendService.generateCoffeeRecommendation(sampleOrderRequest()))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("empty response");
	}

	@Test
	void renderMarkdownToHtmlEscapesHtmlAndRendersGfmTables() {
		String markdown = """
				## Tasting Notes <script>alert(1)</script>

				| Drink | Size | Estimate |
				| --- | --- | --- |
				| Oat Latte | Medium | ~$5.00 |
				""";
		String html = backendService.renderMarkdownToHtml(markdown);
		assertThat(html).contains("<h2>Tasting Notes");
		assertThat(html).doesNotContain("<script>");
		assertThat(html).contains("<table>");
		assertThat(html).contains("<th>Estimate</th>");
		assertThat(html).contains("<td>Oat Latte</td>");
	}

	@Test
	void multiTurnChatPreservesRoleBoundariesAndSkipsBlankMessages() {
		ChatResponse mockResponse = new ChatResponse(
				List.of(new Generation(new AssistantMessage("Try reducing to 1 pump of syrup and using unsweetened almond milk."))));
		when(chatModel.call(any(Prompt.class))).thenReturn(mockResponse);

		List<ChatMessage> history = new ArrayList<>();
		history.add(new ChatMessage(ChatMessage.Role.USER, "Recommend an iced vanilla latte."));
		history.add(null);
		history.add(new ChatMessage(ChatMessage.Role.USER, "   "));
		history.add(new ChatMessage(ChatMessage.Role.ASSISTANT, "Try an Iced Vanilla Oat Latte."));
		history.add(new ChatMessage(ChatMessage.Role.USER, "How can I make it lower calorie?"));

		AiResponse response = backendService.chat(history);
		assertThat(response.markdown()).isEqualTo("Try reducing to 1 pump of syrup and using unsweetened almond milk.");

		ArgumentCaptor<Prompt> promptCaptor = ArgumentCaptor.forClass(Prompt.class);
		verify(chatModel).call(promptCaptor.capture());

		List<Message> sentMessages = promptCaptor.getValue().getInstructions();
		assertThat(sentMessages).hasSize(4);
		assertThat(sentMessages.get(0)).isInstanceOf(SystemMessage.class);
		assertThat(sentMessages.get(0).getText()).contains("coffee assistant");
		assertThat(sentMessages.get(1)).isInstanceOf(UserMessage.class);
		assertThat(sentMessages.get(2)).isInstanceOf(AssistantMessage.class);
		assertThat(sentMessages.get(3)).isInstanceOf(UserMessage.class);
		assertThat(promptCaptor.getValue().getOptions().getModel()).isEqualTo("gemini-3.8-flash");
	}

	@Test
	void chatThrowsIllegalArgumentExceptionWhenHistoryIsNullOrEmpty() {
		assertThatThrownBy(() -> backendService.chat(null))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Conversation history cannot be empty");

		assertThatThrownBy(() -> backendService.chat(List.of()))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Conversation history cannot be empty");
	}

	@Test
	void generateSurpriseRecommendationUsesMockedChatModelWithSavedAndFavoritedDrinks() {
		ChatResponse mockResponse = new ChatResponse(
				List.of(new Generation(new AssistantMessage(SAMPLE_COFFEE_JSON))));
		when(chatModel.call(any(Prompt.class))).thenReturn(mockResponse);

		SavedDrink favorited = new SavedDrink(
				"d1", "barista", "Barista", "Caramel Oat Latte", "Medium iced caramel oat latte.",
				null, "Iced", "Latte", "Medium", "Oat Milk", "Lightly Sweetened",
				"Caramel", "Regular", "$4–$6", true, Instant.now());
		SavedDrink regular = new SavedDrink(
				"d2", "barista", "Barista", "Vanilla Cold Brew", "Large vanilla cold brew.",
				null, "Iced", "Cold Brew", "Large", "Almond Milk", "Regular",
				"Vanilla", "Extra Caffeine", "$4–$6", false, Instant.now());

		CoffeeRecommendationResponse result = backendService.generateSurpriseRecommendation(List.of(favorited, regular));

		assertThat(result.drinkName()).isEqualTo("Spiced Brown Sugar Oat Latte");
		assertThat(result.estimatedCalories()).contains("~185 kcal").contains("estimated");
		assertThat(result.baristaOrderSentence()).contains("medium iced oat milk latte");

		ArgumentCaptor<Prompt> promptCaptor = ArgumentCaptor.forClass(Prompt.class);
		verify(chatModel).call(promptCaptor.capture());

		String userText = promptCaptor.getValue().getInstructions().get(1).getText();
		assertThat(userText)
				.contains("[FAVORITED] Caramel Oat Latte")
				.contains("[SAVED] Vanilla Cold Brew")
				.contains("Caramel Oat Latte, Vanilla Cold Brew");
	}

	@Test
	void generateSurpriseRecommendationThrowsIllegalArgumentExceptionWhenNoDrinksSaved() {
		assertThatThrownBy(() -> backendService.generateSurpriseRecommendation(null))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Save at least one drink");

		assertThatThrownBy(() -> backendService.generateSurpriseRecommendation(List.of()))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Save at least one drink");
	}

	// =========================================================================
	// Controller Endpoint & Validation Tests
	// =========================================================================

	@Test
	void controllerCoffeeEndpointReturnsCoffeeRecommendation() throws Exception {
		ChatResponse mockResponse = new ChatResponse(
				List.of(new Generation(new AssistantMessage(SAMPLE_COFFEE_JSON))));
		when(chatModel.call(any(Prompt.class))).thenReturn(mockResponse);

		mockMvc.perform(post("/ai/coffee")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "temperature": "Iced",
						  "coffeeBase": "Latte",
						  "cupSize": "Medium",
						  "milkPreference": "Oat Milk",
						  "sweetnessLevel": "Lightly Sweetened",
						  "flavorPreference": "Brown Sugar",
						  "caffeinePreference": "Regular",
						  "budget": "$4–$6",
						  "additionalPreferences": "Dairy-free, light ice",
						  "excludedDrinks": []
						}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.drinkName").value("Spiced Brown Sugar Oat Latte"))
				.andExpect(jsonPath("$.cupSize").value("Medium"))
				.andExpect(jsonPath("$.temperature").value("Iced"))
				.andExpect(jsonPath("$.coffeeBase").value("Latte"))
				.andExpect(jsonPath("$.milkChoice").value("Oat Milk"))
				.andExpect(jsonPath("$.espressoShots").value("2 shots of espresso"))
				.andExpect(jsonPath("$.syrupPumps").value("2 pumps brown sugar syrup"))
				.andExpect(jsonPath("$.toppings").value("Light cinnamon dusting"))
				.andExpect(jsonPath("$.estimatedCalories").value("~185 kcal (estimated)"))
				.andExpect(jsonPath("$.estimatedCaffeine").value("~150 mg (estimated)"))
				.andExpect(jsonPath("$.estimatedPriceRange").value("~$4.75–$5.75 (estimated)"))
				.andExpect(jsonPath("$.baristaOrderSentence").exists())
				.andExpect(jsonPath("$.estimateDisclaimer").exists());
	}

	@Test
	void controllerCoffeeValidationRejectsInvalidOptionsAndOversizedNotes() throws Exception {
		mockMvc.perform(post("/ai/coffee")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "temperature": "Boiling",
						  "coffeeBase": "Latte",
						  "cupSize": "Medium",
						  "milkPreference": "Oat Milk",
						  "sweetnessLevel": "Regular",
						  "flavorPreference": "Vanilla",
						  "caffeinePreference": "Regular",
						  "budget": "$4–$6"
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"))
				.andExpect(jsonPath("$.detail").value("temperature: Drink temperature must be Hot, Iced, Blended, or Surprise Me"));

		String oversizedNotes = "A".repeat(501);
		mockMvc.perform(post("/ai/coffee")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "temperature": "Hot",
						  "coffeeBase": "Mocha",
						  "cupSize": "Large",
						  "milkPreference": "Whole Milk",
						  "sweetnessLevel": "Extra Sweet",
						  "flavorPreference": "Chocolate",
						  "caffeinePreference": "Regular",
						  "budget": "$6–$8",
						  "additionalPreferences": "%s"
						}
						""".formatted(oversizedNotes)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"))
				.andExpect(jsonPath("$.detail").value("additionalPreferences: Additional preferences must be 500 characters or fewer"));
	}

	@Test
	void controllerChatEndpointProcessesConversationHistory() throws Exception {
		ChatResponse mockResponse = new ChatResponse(
				List.of(new Generation(new AssistantMessage("Ask for decaf espresso shots to keep caffeine minimal."))));
		when(chatModel.call(any(Prompt.class))).thenReturn(mockResponse);

		mockMvc.perform(post("/ai/chat")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "messages": [
						    { "role": "USER", "content": "I got a vanilla oat latte." },
						    { "role": "ASSISTANT", "content": "Great choice!" },
						    { "role": "USER", "content": "How can I make it caffeine-free?" }
						  ]
						}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.userPrompt").value("How can I make it caffeine-free?"))
				.andExpect(jsonPath("$.markdown").value("Ask for decaf espresso shots to keep caffeine minimal."))
				.andExpect(jsonPath("$.html").value("<p>Ask for decaf espresso shots to keep caffeine minimal.</p>\n"));
	}

	@Test
	void controllerCreateUserEndpointSavesAndReturnsUser() throws Exception {
		User savedUser = new User();
		savedUser.setId(1L);
		savedUser.setFirstName("Jane");
		savedUser.setLastName("Doe");
		when(userRepository.save(any(User.class))).thenReturn(savedUser);

		mockMvc.perform(post("/ai/user")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "Jane",
						  "lastName": "Doe"
						}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(1))
				.andExpect(jsonPath("$.firstName").value("Jane"))
				.andExpect(jsonPath("$.lastName").value("Doe"));

		ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
		verify(userRepository).save(userCaptor.capture());
		assertThat(userCaptor.getValue().getFirstName()).isEqualTo("Jane");
		assertThat(userCaptor.getValue().getLastName()).isEqualTo("Doe");
		assertThat(userCaptor.getValue().getId()).isNull();
	}

	@Test
	void controllerGetAllUsersEndpointReturnsSavedUsers() throws Exception {
		User user1 = new User("Jane", "Doe");
		user1.setId(1L);
		User user2 = new User("John", "Smith");
		user2.setId(2L);
		when(userRepository.findAll()).thenReturn(List.of(user1, user2));

		mockMvc.perform(get("/ai/users")
				.accept(MediaType.APPLICATION_JSON))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].id").value(1))
				.andExpect(jsonPath("$[0].firstName").value("Jane"))
				.andExpect(jsonPath("$[0].lastName").value("Doe"))
				.andExpect(jsonPath("$[1].id").value(2))
				.andExpect(jsonPath("$[1].firstName").value("John"))
				.andExpect(jsonPath("$[1].lastName").value("Smith"));
	}

	@Test
	void controllerCreateUserEndpointRejectsBlankFields() throws Exception {
		mockMvc.perform(post("/ai/user")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "   ",
						  "lastName": ""
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));
	}

	@Test
	void controllerCreateUserEndpointRejectsOversizedNames() throws Exception {
		String longName = "A".repeat(101);
		mockMvc.perform(post("/ai/user")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "firstName": "%s",
						  "lastName": "Doe"
						}
						""".formatted(longName)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));
	}

	@Test
	void controllerChatValidationRejectsBlankMessageContent() throws Exception {
		mockMvc.perform(post("/ai/chat")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "messages": [
						    { "role": "USER", "content": "   " }
						  ]
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));
	}

	@Test
	void controllerChatValidationRejectsEmptyMessages() throws Exception {
		mockMvc.perform(post("/ai/chat")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "messages": []
						}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Invalid Request Parameters"));
	}

	@Test
	void globalExceptionHandlerHandlesUnexpectedRuntimeExceptions() throws Exception {
		when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("Vertex AI quota exceeded"));

		mockMvc.perform(post("/ai/coffee")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "temperature": "Hot",
						  "coffeeBase": "Americano",
						  "cupSize": "Small",
						  "milkPreference": "No Milk",
						  "sweetnessLevel": "Unsweetened",
						  "flavorPreference": "No Added Flavor",
						  "caffeinePreference": "Regular",
						  "budget": "Under $4"
						}
						"""))
				.andExpect(status().isInternalServerError())
				.andExpect(jsonPath("$.title").value("AI Service Error"))
				.andExpect(jsonPath("$.detail").value("Failed to generate a response from the AI service. Please try again shortly."));
	}

	@Test
	void globalExceptionHandlerReturns404ForNoResourceFoundException() {
		GlobalExceptionHandler handler = new GlobalExceptionHandler();
		NoResourceFoundException ex = new NoResourceFoundException(HttpMethod.GET, "/nonexistent.ico", "/nonexistent.ico");

		ProblemDetail problem = handler.handleNoResourceFound(ex);
		assertThat(problem.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
		assertThat(problem.getTitle()).isEqualTo("Not Found");
	}

	// =========================================================================
	// DTO & Application Initialization Tests
	// =========================================================================

	@Test
	void coffeeOrderRequestDefensivelyCopiesExcludedDrinksList() {
		List<String> mutableExcluded = new ArrayList<>();
		mutableExcluded.add("Vanilla Oat Latte");

		CoffeeOrderRequest request = new CoffeeOrderRequest(
				"Hot", "Latte", "Medium", "Oat Milk", "Regular", "Vanilla", "Regular", "$4–$6", "", mutableExcluded);
		mutableExcluded.clear();

		assertThat(request.excludedDrinks()).containsExactly("Vanilla Oat Latte");

		CoffeeOrderRequest nullExcludedRequest = new CoffeeOrderRequest(
				"Hot", "Latte", "Medium", "Oat Milk", "Regular", "Vanilla", "Regular", "$4–$6", "", null);
		assertThat(nullExcludedRequest.excludedDrinks()).isEqualTo(Collections.emptyList());
	}

	@Test
	void chatRequestDefensivelyCopiesMessagesList() {
		List<ChatMessage> mutableList = new ArrayList<>();
		mutableList.add(new ChatMessage(ChatMessage.Role.USER, "Hi"));

		ChatRequest chatRequest = new ChatRequest(mutableList);
		mutableList.clear();

		assertThat(chatRequest.messages()).hasSize(1);
		assertThat(new ChatRequest(null).messages()).isEqualTo(Collections.emptyList());
	}

	@Test
	void chatRequestValidatesNonNullAndEnforcesLastRoleIsUser() {
		List<ChatMessage> listWithNull = new ArrayList<>();
		listWithNull.add(null);
		assertThatThrownBy(() -> new ChatRequest(listWithNull))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("cannot contain null messages");

		List<ChatMessage> listEndingWithAssistant = List.of(
				new ChatMessage(ChatMessage.Role.USER, "Hello"),
				new ChatMessage(ChatMessage.Role.ASSISTANT, "Hi there")
		);
		assertThatThrownBy(() -> new ChatRequest(listEndingWithAssistant))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("The last message in conversation history must have role USER");
	}

	@Test
	void demoApplicationCanBeInstantiated() {
		DemoApplication app = new DemoApplication();
		assertThat(app).isNotNull();
	}

	@Test
	void proxiedBackendServiceDoesNotRetryIllegalArgumentException() {
		try (AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext(ResilienceTestConfig.class)) {
			BackendService proxiedService = ctx.getBean(BackendService.class);
			ChatModel mockChatModel = ctx.getBean(ChatModel.class);

			assertThatThrownBy(() -> proxiedService.chat(List.of()))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("Conversation history cannot be empty");

			when(mockChatModel.call(any(Prompt.class)))
					.thenThrow(new IllegalArgumentException("Invalid model parameter"));

			assertThatThrownBy(() -> proxiedService.chat(List.of(new ChatMessage(ChatMessage.Role.USER, "Hello"))))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("Invalid model parameter");

			verify(mockChatModel, times(1)).call(any(Prompt.class));
		}
	}

	@Configuration(proxyBeanMethods = false)
	@EnableResilientMethods
	static class ResilienceTestConfig {

		@Bean
		ChatModel chatModel() {
			return Mockito.mock(ChatModel.class);
		}

		@Bean
		UserRepository userRepository() {
			return Mockito.mock(UserRepository.class);
		}

		@Bean
		BackendService backendService(ChatModel chatModel, UserRepository userRepository) {
			return new BackendService(chatModel, userRepository);
		}
	}
}
