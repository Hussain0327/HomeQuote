"use strict";
const API_URL = "/api/quotes";
const form = getElement("#quote-form", HTMLFormElement);
const formMessage = getElement("#form-message", HTMLElement);
const constructionType = getElement("#constructionType", HTMLSelectElement);
const houseWall = getElement("#house-wall", SVGElement);
const estimateDetails = getElement("#estimate-details", HTMLElement);
const table = getElement("#quotes-table", HTMLTableSectionElement);
const listMessage = getElement("#list-message", HTMLElement);
const emptyEstimate = [...estimateDetails.childNodes];
function getElement(selector, type) {
    const element = document.querySelector(selector);
    if (!(element instanceof type)) {
        throw new Error(`Missing element: ${selector}`);
    }
    return element;
}
/** Reloads the table. A failure is shown above it, since the quotes themselves are safe. */
async function loadQuotes() {
    try {
        const response = await fetch(API_URL);
        if (!response.ok) {
            throw new Error(await errorDetail(response));
        }
        renderQuotes(await response.json());
        listMessage.textContent = "";
    }
    catch (error) {
        listMessage.textContent = `Saved quotes could not be refreshed. ${errorText(error)}`;
    }
}
async function errorDetail(response) {
    const problem = await response.json().catch(() => ({}));
    return problem.detail ?? "Try again in a moment.";
}
function errorText(error) {
    // fetch rejects with a TypeError when the server cannot be reached.
    if (error instanceof TypeError)
        return "Check that the server is running.";
    return error instanceof Error ? error.message : "Try again in a moment.";
}
function renderQuotes(quotes) {
    table.replaceChildren();
    if (quotes.length === 0) {
        const cell = table.insertRow().insertCell();
        cell.colSpan = 6;
        cell.className = "empty";
        cell.textContent = "No quotes yet. Generate one and it will be saved here.";
    }
    for (const quote of quotes) {
        const row = table.insertRow();
        const { property } = quote;
        const detail = createText("span", `Built ${property.yearBuilt}, ZIP ${property.zipCode}`, "home-detail");
        row
            .insertCell()
            .append(`${sentenceCase(property.constructionType)}, ${property.squareFootage.toLocaleString("en-US")} sq ft`, detail);
        for (const amount of [
            property.propertyValue,
            quote.annualPremium,
            quote.monthlyPremium,
        ]) {
            const cell = row.insertCell();
            cell.className = "amount";
            cell.textContent = formatMoney(amount);
        }
        row
            .insertCell()
            .append(createText("span", sentenceCase(quote.status), `status ${quote.status.toLowerCase()}`));
        const actions = row.insertCell();
        if (quote.status === "GENERATED") {
            actions.append(createButton("Accept", () => acceptQuote(quote.id)), createButton("Reject", () => rejectQuote(quote.id)));
        }
        actions.append(createButton("Delete", () => deleteQuote(quote.id)));
    }
}
function renderEstimate(quote) {
    const breakdown = document.createElement("dl");
    breakdown.className = "breakdown";
    for (const [term, value] of [
        ["Base premium", formatMoney(quote.basePremium)],
        ["Risk multiplier", `× ${quote.riskMultiplier}`],
        [
            "Valid until",
            new Date(quote.expiresAt).toLocaleDateString("en-US", {
                dateStyle: "medium",
            }),
        ],
    ]) {
        const line = document.createElement("div");
        line.append(createText("dt", term), createText("dd", value));
        breakdown.append(line);
    }
    estimateDetails.replaceChildren(createText("p", `${formatMoney(quote.annualPremium)} a year`, "premium"), createText("p", `${formatMoney(quote.monthlyPremium)} a month`, "premium-monthly"), breakdown);
}
function updateHouse() {
    const material = constructionType.value;
    houseWall.setAttribute("fill", material ? `url(#${material})` : "#fff");
}
function createText(tag, text, className = "") {
    const element = document.createElement(tag);
    element.textContent = text;
    element.className = className;
    return element;
}
function sentenceCase(constant) {
    return constant.charAt(0) + constant.slice(1).toLowerCase();
}
function formatMoney(amount) {
    return amount.toLocaleString("en-US", {
        style: "currency",
        currency: "USD",
    });
}
void loadQuotes();
async function createQuote(request) {
    const response = await fetch(API_URL, {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
        },
        body: JSON.stringify(request),
    });
    if (!response.ok) {
        throw new Error(await errorDetail(response));
    }
    return response.json();
}
form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const data = new FormData(form);
    const request = {
        propertyValue: Number(data.get("propertyValue")),
        yearBuilt: Number(data.get("yearBuilt")),
        squareFootage: Number(data.get("squareFootage")),
        zipCode: String(data.get("zipCode")),
        constructionType: data.get("constructionType"),
        roofAge: Number(data.get("roofAge")),
        previousClaims: Number(data.get("previousClaims")),
        coverageAmount: Number(data.get("coverageAmount")),
        deductible: Number(data.get("deductible")),
    };
    formMessage.textContent = "";
    try {
        renderEstimate(await createQuote(request));
        await loadQuotes();
    }
    catch (error) {
        formMessage.textContent = `The quote was not created. ${errorText(error)}`;
    }
});
form.addEventListener("reset", () => {
    formMessage.textContent = "";
    estimateDetails.replaceChildren(...emptyEstimate);
    // The fields are cleared only after this event has been dispatched.
    setTimeout(updateHouse);
});
constructionType.addEventListener("change", updateHouse);
async function acceptQuote(id) {
    await updateQuote(`${API_URL}/${id}/accept`, "POST");
}
async function rejectQuote(id) {
    await updateQuote(`${API_URL}/${id}/reject`, "POST");
}
async function deleteQuote(id) {
    if (!confirm("Are you sure you want to delete this quote?"))
        return;
    await updateQuote(`${API_URL}/${id}`, "DELETE");
}
async function updateQuote(url, method) {
    const response = await fetch(url, { method });
    if (!response.ok) {
        throw new Error(await errorDetail(response));
    }
    await loadQuotes();
}
function createButton(label, action) {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = label;
    button.className = label.toLowerCase();
    button.addEventListener("click", async () => {
        button.disabled = true;
        try {
            await action();
        }
        catch (error) {
            listMessage.textContent = `The quote was not changed. ${errorText(error)}`;
        }
        finally {
            button.disabled = false;
        }
    });
    return button;
}
const sampleButton = getElement("#sample-btn", HTMLButtonElement);
sampleButton.addEventListener("click", () => {
    const sample = {
        propertyValue: 500000,
        yearBuilt: 1996,
        squareFootage: 2500,
        zipCode: "07060",
        constructionType: "WOOD",
        roofAge: 10,
        previousClaims: 1,
        coverageAmount: 300000,
        deductible: 2500,
    };
    for (const [key, value] of Object.entries(sample)) {
        const field = form.elements.namedItem(key);
        if (field instanceof HTMLInputElement ||
            field instanceof HTMLSelectElement) {
            field.value = String(value);
        }
    }
    updateHouse();
});
