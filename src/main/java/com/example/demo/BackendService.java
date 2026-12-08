package com.example.demo;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.google.genai.common.GoogleGenAiThinkingLevel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.example.demo.dto.AiResponse;
import com.example.demo.dto.ChatMessage;
import com.example.demo.dto.CoffeeOrderRequest;
import com.example.demo.dto.CoffeeRecommendationResponse;
import com.example.demo.dto.CreateUserRequest;

@Service
public class BackendService {

	private static final Logger logger = LoggerFactory.getLogger(BackendService.class);

	static final String ESTIMATE_DISCLAIMER =
			"Calories, caffeine, and prices are approximate estimates and vary by cafe, recipe, and serving size. Menu availability depends on your local coffee shop.";

	private static final String COFFEE_SYSTEM_PROMPT = """
			You are BrewBuddy AI, a friendly, knowledgeable personal coffee assistant and barista.
			Your goal is to craft a personalized, delicious, realistic coffee order tailored to the user's exact preferences.
			Rules you MUST follow:
			1. Honor all preferences, especially caffeine level (Decaf must use decaf coffee/espresso), milk choice (No Milk means black/dairy-free with no milk), sweetness (Unsweetened means zero syrups or sugar), budget, and any dietary restrictions or allergies in additional preferences.
			2. If Drink Temperature is "Surprise Me" or Coffee Base is "Let AI Decide", choose a specific, fitting temperature or coffee base rather than repeating "Surprise Me" or "Let AI Decide".
			3. Clearly frame calories, caffeine, and prices as approximate estimates (e.g., "~150 mg (estimated)", "~190 kcal (estimated)", "~$4.75–$5.75 (estimated)").
			4. Do NOT claim or imply that any specific coffee shop chain or brand offers a particular ingredient, syrup, or drink. Keep recommendations cafe-agnostic and easy to order at a typical coffee shop.
			5. Make the baristaOrderSentence natural, polite, concise, and ready to read aloud to a barista.
			6. Return ONLY valid JSON matching the requested schema.
			""";

	private static final String COFFEE_CHAT_SYSTEM_PROMPT = """
			You are BrewBuddy AI, a friendly, knowledgeable personal coffee assistant.
			A user is asking follow-up questions about their personalized coffee recommendation or how to customize it.
			Format your response using clean, well-structured Markdown (headings, bullet points, bold text).
			Do NOT wrap the entire response in a ```markdown or ```html code block.
			Clearly label any nutrition, caffeine, or price figures as estimates, and do NOT claim that specific coffee shop chains offer unverified ingredients or menu items.
			Keep your tone warm, helpful, and concise.
			""";

	private static final String COFFEE_ORDER_TEMPLATE = """
			Create a personalized coffee drink recommendation using these preferences:
			- Drink Temperature: {temperature}
			- Coffee Base: {coffeeBase}
			- Cup Size: {cupSize}
			- Milk Preference: {milkPreference}
			- Sweetness Level: {sweetnessLevel}
			- Flavor Preference: {flavorPreference}
			- Caffeine Preference: {caffeinePreference}
			- Budget: {budget}
			- Additional Preferences / Dietary Notes: {additionalPreferences}
			{excludedSection}

			{format}
			""";

	private static final String SURPRISE_ORDER_TEMPLATE = """
			A BrewBuddy AI user wants a brand-new surprise coffee recommendation based on their saved drinks history.
			Analyze their preferences below, giving extra weight to drinks marked as FAVORITED, and craft a creative, distinct new drink they have not saved yet.

			Saved & Favorited Drinks:
			{savedDrinksSummary}

			Previously Saved Drink Names to Avoid Repeating: {excludedDrinks}

			{format}
			""";

	private final ChatModel chatModel;
	private final UserRepository userRepository;
	private final String modelName;
	private final Parser markdownParser;
	private final HtmlRenderer htmlRenderer;
	private final BeanOutputConverter<CoffeeAiPayload> coffeeOutputConverter;

	public BackendService(ChatModel chatModel, UserRepository userRepository) {
		this(chatModel, userRepository, "gemini-3.8-flash");
	}

	@Autowired
	public BackendService(
			ChatModel chatModel,
			UserRepository userRepository,
			@Value("${spring.ai.google.genai.chat.model:gemini-3.8-flash}") String modelName) {
		this.chatModel = chatModel;
		this.userRepository = userRepository;
		this.modelName = modelName;
		List<Extension> extensions = List.of(TablesExtension.create());
		this.markdownParser = Parser.builder().extensions(extensions).build();
		this.htmlRenderer = HtmlRenderer.builder().extensions(extensions).escapeHtml(true).build();
		this.coffeeOutputConverter = new BeanOutputConverter<>(CoffeeAiPayload.class);
	}

	public User saveUser(CreateUserRequest request) {
		User user = new User();
		user.setFirstName(request.firstName().trim());
		user.setLastName(request.lastName().trim());
		return this.userRepository.save(user);
	}

	public User saveUser(User user) {
		return this.userRepository.save(user);
	}

	public List<User> getAllUsers() {
		List<User> users = new ArrayList<>();
		this.userRepository.findAll().forEach(users::add);
		return users;
	}

	/**
	 * Builds a structured coffee customization prompt, calls Gemini, and parses a structured coffee order.
	 */
	@Retryable(includes = { RuntimeException.class }, excludes = { IllegalArgumentException.class }, maxRetries = 3, delay = 2000, multiplier = 2)
	public CoffeeRecommendationResponse generateCoffeeRecommendation(CoffeeOrderRequest request) {
		if (request == null) {
			throw new IllegalArgumentException("Coffee order request cannot be null.");
		}

		String excludedSection = "";
		if (!request.excludedDrinks().isEmpty()) {
			excludedSection = "- Previously Suggested Drinks to Avoid Repeating (suggest a creative, distinct alternative): "
					+ String.join(", ", request.excludedDrinks());
		}

		PromptTemplate template = new PromptTemplate(COFFEE_ORDER_TEMPLATE);
		String userPrompt = template.render(Map.ofEntries(
				Map.entry("temperature", request.temperature().trim()),
				Map.entry("coffeeBase", request.coffeeBase().trim()),
				Map.entry("cupSize", request.cupSize().trim()),
				Map.entry("milkPreference", request.milkPreference().trim()),
				Map.entry("sweetnessLevel", request.sweetnessLevel().trim()),
				Map.entry("flavorPreference", request.flavorPreference().trim()),
				Map.entry("caffeinePreference", request.caffeinePreference().trim()),
				Map.entry("budget", normalizeBudgetDisplay(request.budget())),
				Map.entry("additionalPreferences", defaultIfBlank(request.additionalPreferences(), "None specified")),
				Map.entry("excludedSection", excludedSection),
				Map.entry("format", this.coffeeOutputConverter.getFormat())
		)).trim();

		List<Message> messages = List.of(
				new SystemMessage(COFFEE_SYSTEM_PROMPT),
				new UserMessage(userPrompt));

		GoogleGenAiChatOptions options = GoogleGenAiChatOptions.builder()
				.model(this.modelName)
				.thinkingLevel(GoogleGenAiThinkingLevel.LOW)
				.responseMimeType("application/json")
				.temperature(0.8)
				.build();

		String rawJson = callModel(new Prompt(messages, options));
		String cleanUserSummary = String.format(
				Locale.ROOT,
				"Preferences: %s %s %s, %s, %s sweetness, %s flavor, %s caffeine, %s budget. Additional notes: %s",
				request.cupSize(),
				request.temperature(),
				request.coffeeBase(),
				request.milkPreference(),
				request.sweetnessLevel(),
				request.flavorPreference(),
				request.caffeinePreference(),
				normalizeBudgetDisplay(request.budget()),
				defaultIfBlank(request.additionalPreferences(), "None"));

		return parseAndBuildCoffeeResponse(
				rawJson,
				"Surprise Me".equals(request.temperature()) ? "Iced" : request.temperature().trim(),
				"Let AI Decide".equals(request.coffeeBase()) ? "Latte" : request.coffeeBase().trim(),
				request.cupSize().trim(),
				request.milkPreference().trim(),
				cleanUserSummary);
	}

	/**
	 * Generates a new surprise coffee recommendation tailored to the user's saved and favorited drinks.
	 */
	@Retryable(includes = { RuntimeException.class }, excludes = { IllegalArgumentException.class }, maxRetries = 3, delay = 2000, multiplier = 2)
	public CoffeeRecommendationResponse generateSurpriseRecommendation(List<SavedDrink> savedDrinks) {
		if (savedDrinks == null || savedDrinks.isEmpty()) {
			throw new IllegalArgumentException("Save at least one drink before requesting a surprise recommendation.");
		}

		StringBuilder summaryBuilder = new StringBuilder();
		List<String> excludedNames = new ArrayList<>();
		for (SavedDrink drink : savedDrinks) {
			if (drink == null || !StringUtils.hasText(drink.getDrinkName())) {
				continue;
			}
			String name = drink.getDrinkName().trim();
			excludedNames.add(name);
			summaryBuilder.append("- ")
					.append(drink.isFavorite() ? "[FAVORITED] " : "[SAVED] ")
					.append(name)
					.append(" (")
					.append(defaultIfBlank(drink.getCupSize(), "Medium")).append(", ")
					.append(defaultIfBlank(drink.getTemperature(), "Hot")).append(", ")
					.append(defaultIfBlank(drink.getCoffeeBase(), "Coffee")).append(", ")
					.append(defaultIfBlank(drink.getMilkChoice(), "Standard Milk")).append(", ")
					.append(defaultIfBlank(drink.getSweetnessLevel(), "Regular")).append(" sweetness, ")
					.append(defaultIfBlank(drink.getFlavorPreference(), "No Added Flavor")).append(", ")
					.append(defaultIfBlank(drink.getCaffeinePreference(), "Regular")).append(" caffeine, ")
					.append(normalizeBudgetDisplay(drink.getBudget())).append(" budget")
					.append(")\n");
		}

		if (excludedNames.isEmpty()) {
			throw new IllegalArgumentException("Save at least one drink before requesting a surprise recommendation.");
		}

		PromptTemplate template = new PromptTemplate(SURPRISE_ORDER_TEMPLATE);
		String userPrompt = template.render(Map.of(
				"savedDrinksSummary", summaryBuilder.toString().trim(),
				"excludedDrinks", String.join(", ", excludedNames),
				"format", this.coffeeOutputConverter.getFormat()
		)).trim();

		List<Message> messages = List.of(
				new SystemMessage(COFFEE_SYSTEM_PROMPT),
				new UserMessage(userPrompt));

		GoogleGenAiChatOptions options = GoogleGenAiChatOptions.builder()
				.model(this.modelName)
				.thinkingLevel(GoogleGenAiThinkingLevel.LOW)
				.responseMimeType("application/json")
				.temperature(0.85)
				.build();

		String rawJson = callModel(new Prompt(messages, options));
		return parseAndBuildCoffeeResponse(
				rawJson,
				"Iced",
				"Latte",
				"Medium",
				"Oat Milk",
				"Surprise recommendation based on " + excludedNames.size() + " saved drink(s)");
	}

	private CoffeeRecommendationResponse parseAndBuildCoffeeResponse(
			String rawJson,
			String fallbackTemp,
			String fallbackBase,
			String fallbackSize,
			String fallbackMilk,
			String cleanUserSummary) {
		if (!StringUtils.hasText(rawJson)) {
			throw new IllegalStateException("The AI coffee assistant returned an empty response.");
		}

		CoffeeAiPayload payload = this.coffeeOutputConverter.convert(rawJson);
		if (payload == null || !StringUtils.hasText(payload.drinkName()) || !StringUtils.hasText(payload.baristaOrderSentence())) {
			throw new IllegalStateException("The AI coffee assistant returned an incomplete coffee recommendation.");
		}

		String drinkName = payload.drinkName().trim();
		String description = defaultIfBlank(payload.description(), "A custom-crafted coffee beverage tailored to your taste profile.");
		String cupSize = defaultIfBlank(payload.cupSize(), fallbackSize);
		String temperature = defaultIfBlank(payload.temperature(), fallbackTemp);
		String coffeeBase = defaultIfBlank(payload.coffeeBase(), fallbackBase);
		String milkChoice = defaultIfBlank(payload.milkChoice(), fallbackMilk);
		String espressoShots = defaultIfBlank(payload.espressoShots(), "Standard for selected size");
		String syrupPumps = defaultIfBlank(payload.syrupPumps(), "None");
		String toppings = defaultIfBlank(payload.toppings(), "None");
		String estimatedCaffeine = ensureEstimateLabel(payload.estimatedCaffeine(), "Varies by roast and shot count (estimated)");
		String estimatedCalories = ensureEstimateLabel(payload.estimatedCalories(), "Varies by milk and syrup choices (estimated)");
		String estimatedPriceRange = ensureEstimateLabel(payload.estimatedPriceRange(), "Varies by cafe and location (estimated)");
		String matchExplanation = defaultIfBlank(payload.matchExplanation(), "Tailored to match your saved and favorited coffee tastes.");
		String baristaOrderSentence = payload.baristaOrderSentence().trim();

		String summaryMarkdown = String.join("\n",
				"### " + drinkName,
				description,
				"- **Size & Temperature:** " + cupSize + " " + temperature,
				"- **Base & Milk:** " + coffeeBase + " with " + milkChoice,
				"- **Espresso Shots:** " + espressoShots,
				"- **Syrup Pumps:** " + syrupPumps,
				"- **Toppings:** " + toppings,
				"- **Estimated Caffeine:** " + estimatedCaffeine,
				"- **Estimated Calories:** " + estimatedCalories,
				"- **Estimated Price Range:** " + estimatedPriceRange,
				"- **Barista Order:** \"" + baristaOrderSentence + "\"");

		return new CoffeeRecommendationResponse(
				drinkName,
				description,
				cupSize,
				temperature,
				coffeeBase,
				milkChoice,
				espressoShots,
				syrupPumps,
				toppings,
				estimatedCaffeine,
				estimatedCalories,
				estimatedPriceRange,
				matchExplanation,
				baristaOrderSentence,
				ESTIMATE_DISCLAIMER,
				cleanUserSummary,
				summaryMarkdown);
	}

	/**
	 * Conducts a multi-turn conversation using native UserMessage and AssistantMessage role boundaries.
	 */
	@Retryable(includes = { RuntimeException.class }, excludes = { IllegalArgumentException.class }, maxRetries = 3, delay = 2000, multiplier = 2)
	public AiResponse chat(List<ChatMessage> conversationHistory) {
		if (conversationHistory == null || conversationHistory.isEmpty()) {
			throw new IllegalArgumentException("Conversation history cannot be empty.");
		}
		String latestUserMessage = conversationHistory.get(conversationHistory.size() - 1).content();
		String markdown = callChatWithHistory(conversationHistory);
		return new AiResponse(latestUserMessage, markdown, renderMarkdownToHtml(markdown));
	}

	private String callChatWithHistory(List<ChatMessage> conversationHistory) {
		List<Message> messages = new ArrayList<>(conversationHistory.size() + 1);
		messages.add(new SystemMessage(COFFEE_CHAT_SYSTEM_PROMPT));

		for (ChatMessage msg : conversationHistory) {
			if (msg == null || !StringUtils.hasText(msg.content())) {
				continue;
			}
			if (msg.role() == ChatMessage.Role.ASSISTANT) {
				messages.add(new AssistantMessage(msg.content().trim()));
			} else {
				messages.add(new UserMessage(msg.content().trim()));
			}
		}

		GoogleGenAiChatOptions options = GoogleGenAiChatOptions.builder()
				.model(this.modelName)
				.thinkingLevel(GoogleGenAiThinkingLevel.LOW)
				.build();

		return callModel(new Prompt(messages, options));
	}

	private String callModel(Prompt prompt) {
		ChatResponse response = this.chatModel.call(prompt);
		logTokenUsage(response);

		if (response == null) {
			return "";
		}
		Generation result = response.getResult();
		if (result == null) {
			return "";
		}
		AssistantMessage output = result.getOutput();
		if (output == null) {
			return "";
		}
		String text = output.getText();
		return text != null ? text.trim() : "";
	}

	private void logTokenUsage(ChatResponse response) {
		if (response != null && response.getMetadata() != null && response.getMetadata().getUsage() != null) {
			Usage usage = response.getMetadata().getUsage();
			logger.debug("GenAI Token Usage - prompt: {}, completion: {}, total: {}",
					usage.getPromptTokens(), usage.getCompletionTokens(), usage.getTotalTokens());
		}
	}

	public String renderMarkdownToHtml(String markdown) {
		if (!StringUtils.hasText(markdown)) {
			return "";
		}
		Node document = this.markdownParser.parse(markdown);
		return this.htmlRenderer.render(document);
	}

	private static String defaultIfBlank(String value, String fallback) {
		return StringUtils.hasText(value) ? value.trim() : fallback;
	}

	private static String normalizeBudgetDisplay(String budget) {
		if (!StringUtils.hasText(budget)) {
			return "No Preference";
		}
		return budget.trim().replace("-", "–");
	}

	private static String ensureEstimateLabel(String value, String fallback) {
		if (!StringUtils.hasText(value)) {
			return fallback;
		}
		String trimmed = value.trim();
		String lower = trimmed.toLowerCase(Locale.ROOT);
		if (lower.contains("est")) {
			return trimmed;
		}
		return trimmed + " (estimated)";
	}

	/**
	 * Internal schema target used to deserialize structured JSON output from Gemini.
	 */
	public record CoffeeAiPayload(
			String drinkName,
			String description,
			String cupSize,
			String temperature,
			String coffeeBase,
			String milkChoice,
			String espressoShots,
			String syrupPumps,
			String toppings,
			String estimatedCaffeine,
			String estimatedCalories,
			String estimatedPriceRange,
			String matchExplanation,
			String baristaOrderSentence) {
	}
}
