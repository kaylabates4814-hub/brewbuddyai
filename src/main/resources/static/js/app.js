/**
 * Frontend controller for BrewBuddy AI – Your Personal Coffee Assistant.
 */
import { attachCsrfToForm, getCsrfHeaders, loadCurrentUser } from '/js/auth.js';

attachCsrfToForm(document.getElementById('logoutForm'));
loadCurrentUser('currentUsername');

const coffeeForm = document.getElementById('coffeeForm');
const coffeeBaseSelect = document.getElementById('coffeeBase');
const milkPreferenceSelect = document.getElementById('milkPreference');
const flavorPreferenceSelect = document.getElementById('flavorPreference');
const additionalPreferencesInput = document.getElementById('additionalPreferences');

const generateBtn = document.getElementById('generateBtn');
const generateBtnSpinner = document.getElementById('generateBtnSpinner');
const generateBtnText = document.getElementById('generateBtnText');
const formResetBtn = document.getElementById('formResetBtn');

const loadingIndicator = document.getElementById('loadingIndicator');
const errorDisplay = document.getElementById('errorDisplay');
const errorMessage = document.getElementById('errorMessage');

const recommendationCard = document.getElementById('recommendationCard');
const resultDrinkName = document.getElementById('resultDrinkName');
const resultDescription = document.getElementById('resultDescription');
const resultBadgeSize = document.getElementById('resultBadgeSize');
const resultBadgeTemp = document.getElementById('resultBadgeTemp');
const resultBadgeBase = document.getElementById('resultBadgeBase');
const resultBadgeMilk = document.getElementById('resultBadgeMilk');
const resultCalories = document.getElementById('resultCalories');
const resultCaffeine = document.getElementById('resultCaffeine');
const resultPrice = document.getElementById('resultPrice');
const resultSizeAndTemp = document.getElementById('resultSizeAndTemp');
const resultBaseAndMilk = document.getElementById('resultBaseAndMilk');
const resultEspressoShots = document.getElementById('resultEspressoShots');
const resultSyrupPumps = document.getElementById('resultSyrupPumps');
const resultToppings = document.getElementById('resultToppings');
const resultMatchExplanation = document.getElementById('resultMatchExplanation');
const resultBaristaOrder = document.getElementById('resultBaristaOrder');
const resultDisclaimer = document.getElementById('resultDisclaimer');

const copyOrderBtn = document.getElementById('copyOrderBtn');
const copyOrderBtnText = document.getElementById('copyOrderBtnText');
const copyOrderStatus = document.getElementById('copyOrderStatus');
const saveDrinkBtn = document.getElementById('saveDrinkBtn');
const saveDrinkStatus = document.getElementById('saveDrinkStatus');
const generateAnotherBtn = document.getElementById('generateAnotherBtn');
const resetPreferencesBtn = document.getElementById('resetPreferencesBtn');

const chatContainer = document.getElementById('chatContainer');
const chatForm = document.getElementById('chatForm');
const chatInput = document.getElementById('chatInput');
const sendChatBtn = document.getElementById('sendChatBtn');
const sendChatSpinner = document.getElementById('sendChatSpinner');
const sendChatLabel = document.getElementById('sendChatLabel');
const chatHistoryDisplay = document.getElementById('chatHistoryDisplay');

let conversationHistory = [];
let previousDrinkNames = [];
let copyResetTimeout = null;
let lastRecommendation = null;
let lastOrderPreferences = null;

function getCheckedRadioValue(name, fallback) {
    const selected = coffeeForm.querySelector(`input[name="${name}"]:checked`);
    return selected ? selected.value : fallback;
}

function buildOrderPayload(excludePrevious) {
    return {
        temperature: getCheckedRadioValue('temperature', 'Hot'),
        coffeeBase: coffeeBaseSelect.value,
        cupSize: getCheckedRadioValue('cupSize', 'Medium'),
        milkPreference: milkPreferenceSelect.value,
        sweetnessLevel: getCheckedRadioValue('sweetnessLevel', 'Regular'),
        flavorPreference: flavorPreferenceSelect.value,
        caffeinePreference: getCheckedRadioValue('caffeinePreference', 'Regular'),
        budget: getCheckedRadioValue('budget', '$4–$6'),
        additionalPreferences: additionalPreferencesInput.value.trim(),
        excludedDrinks: excludePrevious ? previousDrinkNames.slice(-10) : []
    };
}

function setGenerateLoading(isLoading) {
    generateBtn.disabled = isLoading;
    generateAnotherBtn.disabled = isLoading;
    formResetBtn.disabled = isLoading;
    resetPreferencesBtn.disabled = isLoading;
    generateBtn.setAttribute('aria-busy', String(isLoading));
    generateAnotherBtn.setAttribute('aria-busy', String(isLoading));
    generateBtnSpinner.classList.toggle('hidden', !isLoading);
    generateBtnText.textContent = isLoading ? 'Brewing Order...' : 'Generate My Coffee Order';
    generateAnotherBtn.textContent = isLoading ? 'Brewing Another...' : 'Generate Another Order';
    loadingIndicator.classList.toggle('hidden', !isLoading);
}

function setChatLoading(isLoading) {
    sendChatBtn.disabled = isLoading;
    chatInput.disabled = isLoading;
    sendChatBtn.setAttribute('aria-busy', String(isLoading));
    sendChatSpinner.classList.toggle('hidden', !isLoading);
    sendChatLabel.textContent = isLoading ? 'Thinking...' : 'Ask Barista';
}

function displayError(message) {
    if (message) {
        errorMessage.textContent = message;
        errorDisplay.classList.remove('hidden');
    } else {
        errorMessage.textContent = '';
        errorDisplay.classList.add('hidden');
    }
}

function resetCopyButtonState() {
    if (copyResetTimeout) {
        clearTimeout(copyResetTimeout);
        copyResetTimeout = null;
    }
    copyOrderBtnText.textContent = 'Copy My Order';
    copyOrderStatus.textContent = '';
    copyOrderStatus.classList.add('hidden');
}

function renderRecommendation(data) {
    resultDrinkName.textContent = data.drinkName || 'Custom BrewBuddy Drink';
    resultDescription.textContent = data.description || '';

    resultBadgeSize.textContent = `Size: ${data.cupSize || 'Medium'}`;
    resultBadgeTemp.textContent = `Temp: ${data.temperature || 'Hot'}`;
    resultBadgeBase.textContent = `Base: ${data.coffeeBase || 'Coffee'}`;
    resultBadgeMilk.textContent = `Milk: ${data.milkChoice || 'Custom'}`;

    resultCalories.textContent = data.estimatedCalories || 'Estimate unavailable';
    resultCaffeine.textContent = data.estimatedCaffeine || 'Estimate unavailable';
    resultPrice.textContent = data.estimatedPriceRange || 'Estimate unavailable';

    resultSizeAndTemp.textContent = `${data.cupSize || 'Medium'} • ${data.temperature || 'Hot'}`;
    resultBaseAndMilk.textContent = `${data.coffeeBase || 'Coffee'} with ${data.milkChoice || 'No Milk'}`;
    resultEspressoShots.textContent = data.espressoShots || 'Standard';
    resultSyrupPumps.textContent = data.syrupPumps || 'None';
    resultToppings.textContent = data.toppings || 'None';

    resultMatchExplanation.textContent = data.matchExplanation || '';
    resultBaristaOrder.textContent = data.baristaOrderSentence || '';
    resultDisclaimer.textContent = data.estimateDisclaimer
        || 'Calories, caffeine, and prices are approximate estimates and vary by cafe.';

    resetCopyButtonState();
    resetSaveDrinkState();
    recommendationCard.classList.remove('hidden');
}

function resetSaveDrinkState() {
    saveDrinkBtn.disabled = false;
    saveDrinkBtn.textContent = 'Save to my drinks';
    saveDrinkStatus.textContent = '';
    saveDrinkStatus.classList.add('hidden');
}

function appendMessageToChat(role, content) {
    const wrapper = document.createElement('div');
    wrapper.className = 'mb-3 last:mb-0 p-3.5 rounded-lg border ' +
        (role === 'USER'
            ? 'bg-amber-50/70 border-amber-200'
            : 'bg-white border-stone-200');

    const senderLabel = document.createElement('strong');
    senderLabel.className = role === 'USER'
        ? 'text-amber-900 block mb-1 text-sm'
        : 'text-stone-800 block mb-1 text-sm';
    senderLabel.textContent = role === 'USER' ? 'You:' : 'BrewBuddy AI:';

    const body = document.createElement('div');
    if (role === 'USER') {
        body.className = 'text-stone-800 whitespace-pre-wrap text-sm';
        body.textContent = content;
    } else {
        body.className = 'markdown-body text-stone-800 leading-relaxed text-sm';
        body.innerHTML = content;
    }

    wrapper.appendChild(senderLabel);
    wrapper.appendChild(body);
    chatHistoryDisplay.appendChild(wrapper);
    chatHistoryDisplay.scrollTop = chatHistoryDisplay.scrollHeight;
}

async function extractErrorMessage(response) {
    try {
        const contentType = response.headers.get('content-type') || '';
        if (contentType.includes('application/problem+json') || contentType.includes('application/json')) {
            const problem = await response.json();
            return problem.detail || problem.title || `Request failed (HTTP ${response.status}).`;
        }
        if (response.redirected && response.url && response.url.includes('/login')) {
            return 'Your session expired. Please sign in again.';
        }
        const text = await response.text();
        return text && text.trim() ? text : `Request failed (HTTP ${response.status}).`;
    } catch {
        return `Unable to complete the request (HTTP ${response.status}).`;
    }
}

async function requestCoffeeRecommendation(excludePrevious) {
    setGenerateLoading(true);
    displayError(null);

    if (!excludePrevious) {
        previousDrinkNames = [];
    }

    const payload = buildOrderPayload(excludePrevious);

    try {
        const csrfHeaders = await getCsrfHeaders();
        const response = await fetch('/ai/coffee', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...csrfHeaders
            },
            credentials: 'same-origin',
            body: JSON.stringify(payload)
        });

        if (!response.ok) {
            const errDetail = await extractErrorMessage(response);
            throw new Error(errDetail);
        }

        const data = await response.json();
        lastRecommendation = data;
        lastOrderPreferences = payload;
        if (data.drinkName && !previousDrinkNames.includes(data.drinkName)) {
            previousDrinkNames.push(data.drinkName);
            if (previousDrinkNames.length > 10) {
                previousDrinkNames = previousDrinkNames.slice(-10);
            }
        }

        renderRecommendation(data);

        conversationHistory = [
            { role: 'USER', content: data.userPrompt || 'Recommend a personalized coffee order.' },
            { role: 'ASSISTANT', content: data.summaryMarkdown || data.drinkName }
        ];
        chatHistoryDisplay.replaceChildren();
        chatContainer.classList.remove('hidden');

        recommendationCard.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    } catch (err) {
        console.error('Coffee recommendation error:', err);
        displayError(`We couldn't brew your coffee recommendation right now: ${err.message}`);
    } finally {
        setGenerateLoading(false);
    }
}

function resetPreferences() {
    coffeeForm.reset();
    previousDrinkNames = [];
    conversationHistory = [];
    lastRecommendation = null;
    lastOrderPreferences = null;
    displayError(null);
    resetCopyButtonState();
    resetSaveDrinkState();
    recommendationCard.classList.add('hidden');
    chatHistoryDisplay.replaceChildren();
    chatContainer.classList.add('hidden');
    coffeeForm.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

async function copyOrderToClipboard() {
    const sentence = (resultBaristaOrder.textContent || '').trim();
    if (!sentence) {
        return;
    }

    try {
        if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
            await navigator.clipboard.writeText(sentence);
        } else {
            const tempTextarea = document.createElement('textarea');
            tempTextarea.value = sentence;
            tempTextarea.setAttribute('readonly', '');
            tempTextarea.style.position = 'fixed';
            tempTextarea.style.opacity = '0';
            document.body.appendChild(tempTextarea);
            tempTextarea.select();
            document.execCommand('copy');
            document.body.removeChild(tempTextarea);
        }

        copyOrderBtnText.textContent = 'Copied!';
        copyOrderStatus.textContent = 'Ordering sentence copied to your clipboard.';
        copyOrderStatus.classList.remove('hidden');

        if (copyResetTimeout) {
            clearTimeout(copyResetTimeout);
        }
        copyResetTimeout = setTimeout(resetCopyButtonState, 2500);
    } catch (err) {
        console.error('Clipboard copy failed:', err);
        copyOrderStatus.textContent = 'Could not access clipboard automatically. Please copy the text manually.';
        copyOrderStatus.classList.remove('hidden');
    }
}

coffeeForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    await requestCoffeeRecommendation(false);
});

generateAnotherBtn.addEventListener('click', async () => {
    await requestCoffeeRecommendation(true);
});

formResetBtn.addEventListener('click', resetPreferences);
resetPreferencesBtn.addEventListener('click', resetPreferences);
copyOrderBtn.addEventListener('click', copyOrderToClipboard);

async function saveCurrentDrink() {
    if (!lastRecommendation || !lastRecommendation.drinkName || !lastRecommendation.baristaOrderSentence) {
        return;
    }

    saveDrinkBtn.disabled = true;
    saveDrinkBtn.textContent = 'Saving...';
    saveDrinkStatus.classList.add('hidden');
    displayError(null);

    const prefs = lastOrderPreferences || {};
    const body = {
        drinkName: lastRecommendation.drinkName,
        baristaOrderSentence: lastRecommendation.baristaOrderSentence,
        description: lastRecommendation.description || '',
        temperature: lastRecommendation.temperature || prefs.temperature || '',
        coffeeBase: lastRecommendation.coffeeBase || prefs.coffeeBase || '',
        cupSize: lastRecommendation.cupSize || prefs.cupSize || '',
        milkChoice: lastRecommendation.milkChoice || prefs.milkPreference || '',
        sweetnessLevel: prefs.sweetnessLevel || '',
        flavorPreference: prefs.flavorPreference || '',
        caffeinePreference: prefs.caffeinePreference || '',
        budget: prefs.budget || ''
    };

    try {
        const csrfHeaders = await getCsrfHeaders();
        const response = await fetch('/api/drinks', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...csrfHeaders
            },
            credentials: 'same-origin',
            body: JSON.stringify(body)
        });

        if (!response.ok) {
            const errDetail = await extractErrorMessage(response);
            throw new Error(errDetail);
        }

        saveDrinkBtn.textContent = 'Saved to My Drinks';
        saveDrinkStatus.textContent = 'Saved! View it anytime on the My Drinks page.';
        saveDrinkStatus.classList.remove('hidden');
    } catch (err) {
        console.error('Error saving drink:', err);
        saveDrinkBtn.disabled = false;
        saveDrinkBtn.textContent = 'Save to my drinks';
        displayError(`Could not save drink: ${err.message}`);
    }
}

saveDrinkBtn.addEventListener('click', saveCurrentDrink);

chatForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const userText = chatInput.value.trim();
    if (!userText) {
        return;
    }

    chatInput.value = '';
    displayError(null);
    appendMessageToChat('USER', userText);
    conversationHistory.push({ role: 'USER', content: userText });

    setChatLoading(true);

    try {
        const csrfHeaders = await getCsrfHeaders();
        const response = await fetch('/ai/chat', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                ...csrfHeaders
            },
            credentials: 'same-origin',
            body: JSON.stringify({ messages: conversationHistory })
        });

        if (!response.ok) {
            const errDetail = await extractErrorMessage(response);
            throw new Error(errDetail);
        }

        const data = await response.json();
        conversationHistory.push({ role: 'ASSISTANT', content: data.markdown });
        appendMessageToChat('ASSISTANT', data.html);
    } catch (err) {
        console.error('Coffee chat error:', err);
        conversationHistory.pop();
        displayError(`Failed to send follow-up question: ${err.message}`);
    } finally {
        setChatLoading(false);
        chatInput.focus();
    }
});
