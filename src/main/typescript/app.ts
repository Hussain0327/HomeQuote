type ConstructionType = "WOOD" | "BRICK" | "CONCRETE" | "STEEL" | "MASONRY";

type QuoteStatus = "DRAFT" | "GENERATED" | "ACCEPTED" | "REJECTED" | "EXPIRED";

interface Property {
  propertyValue: number;
  yearBuilt: number;
  squareFootage: number;
  zipCode: string;
  constructionType: ConstructionType;
  roofAge: number;
  previousClaims: number;
}

interface Coverage {
  coverageAmount: number;
  deductible: number;
}

interface QuoteRequest extends Property, Coverage {}

interface QuoteResponse {
  id: string;
  property: Property;
  coverage: Coverage;
  basePremium: number;
  riskMultiplier: number;
  annualPremium: number;
  monthlyPremium: number;
  status: QuoteStatus;
  createdAt: string;
  expiresAt: string;
}

const API_URL = "/api/quotes";

const form = document.querySelector<HTMLFormElement>("#quote-form")!;
const table = document.querySelector<HTMLTableSectionElement>("#quotes-table")!;

async function loadQuotes(): Promise<void> {
  const response = await fetch(API_URL);

  if (!response.ok) {
    throw new Error("Failed to load quotes");
  }

  const quotes: QuoteResponse[] = await response.json();

  renderQuotes(quotes);
}

function renderQuotes(quotes: QuoteResponse[]): void {
  table.replaceChildren();

  for (const quote of quotes) {
    const row = table.insertRow();

    row.insertCell().textContent = quote.id.slice(0, 8);
    row.insertCell().textContent = formatMoney(quote.property.propertyValue);
    row.insertCell().textContent = formatMoney(quote.annualPremium);
    row.insertCell().textContent = formatMoney(quote.monthlyPremium);

    const status = document.createElement("span");
    status.className = `status ${quote.status.toLowerCase()}`;
    status.textContent = quote.status;
    row.insertCell().append(status);

    const actions = row.insertCell();

    if (quote.status === "GENERATED") {
      actions.append(
        createButton("Accept", () => acceptQuote(quote.id)),
        createButton("Reject", () => rejectQuote(quote.id)),
      );
    }

    actions.append(createButton("Delete", () => deleteQuote(quote.id)));
  }
}

function formatMoney(amount: number): string {
  return amount.toLocaleString("en-US", {
    style: "currency",
    currency: "USD",
  });
}

loadQuotes().catch(console.error);

async function createQuote(request: QuoteRequest): Promise<QuoteResponse> {
  const response = await fetch(API_URL, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(request),
  });

  if (!response.ok) {
    const error = await response.json();
    throw new Error(error.detail ?? "Failed to create quote");
  }

  return response.json();
}

form.addEventListener("submit", async (event) => {
  event.preventDefault();

  const data = new FormData(form);

  const request: QuoteRequest = {
    propertyValue: Number(data.get("propertyValue")),
    yearBuilt: Number(data.get("yearBuilt")),
    squareFootage: Number(data.get("squareFootage")),
    zipCode: String(data.get("zipCode")),
    constructionType: data.get("constructionType") as ConstructionType,
    roofAge: Number(data.get("roofAge")),
    previousClaims: Number(data.get("previousClaims")),
    coverageAmount: Number(data.get("coverageAmount")),
    deductible: Number(data.get("deductible")),
  };

  try {
    await createQuote(request);
    form.reset();
    await loadQuotes();
  } catch (error) {
    alert(error instanceof Error ? error.message : "Something went wrong");
  }
});

async function acceptQuote(id: string): Promise<void> {
  await updateQuote(`${API_URL}/${id}/accept`, "POST");
}

async function rejectQuote(id: string): Promise<void> {
  await updateQuote(`${API_URL}/${id}/reject`, "POST");
}

async function deleteQuote(id: string): Promise<void> {
  if (!confirm("Are you sure you want to delete this quote?")) return;

  await updateQuote(`${API_URL}/${id}`, "DELETE");
}

async function updateQuote(
  url: string,
  method: "POST" | "DELETE",
): Promise<void> {
  const response = await fetch(url, { method });

  if (!response.ok) {
    const error = await response.json();
    throw new Error(error.detail ?? "Operation failed");
  }

  await loadQuotes();
}

function createButton(
  label: string,
  action: () => Promise<void>,
): HTMLButtonElement {
  const button = document.createElement("button");

  button.type = "button";
  button.textContent = label;
  button.className = label.toLowerCase();

  button.addEventListener("click", async () => {
    button.disabled = true;

    try {
      await action();
    } catch (error) {
      alert(error instanceof Error ? error.message : "Operation failed");
    } finally {
      button.disabled = false;
    }
  });

  return button;
}

const sampleButton = document.querySelector<HTMLButtonElement>("#sample-btn")!;

sampleButton.addEventListener("click", () => {
  const sample: QuoteRequest = {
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

    if (
      field instanceof HTMLInputElement ||
      field instanceof HTMLSelectElement
    ) {
      field.value = String(value);
    }
  }
});
