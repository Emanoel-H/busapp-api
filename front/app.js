const SESSION_KEY = "busapp.session";
const API_URL = "http://localhost:8080";

const loginSection = document.getElementById("login-section");
const sessionBox = document.getElementById("session");
const sessionInfo = document.getElementById("session-info");
const loginError = document.getElementById("login-error");
const tripsList = document.getElementById("trips");
const tripsMessage = document.getElementById("trips-message");
const logoutButton = document.getElementById("logout-button");
const loginForm = document.getElementById("login-form");
const purchaseBox = document.getElementById("purchase-box");
const purchaseMessage = document.getElementById("purchase-message");
const travelDate = document.getElementById("travel-date");
const tripsSection = document.getElementById("trips-section");

function showLoginError(message) {
    loginError.textContent = message;
    loginError.hidden = false;
    showSession();
}

function showSession() {
    const session = getSession();

    purchaseBox.hidden = session === null || session.role !== "TRAVELER";

    if (session === null) {
        sessionBox.hidden = true;
        loginSection.hidden = false;
        return;
    }

    sessionInfo.textContent = session.email + " (" + session.role + ")";
    sessionBox.hidden = false;
    loginSection.hidden = true;
}

logoutButton.addEventListener("click", () => {
    sessionStorage.removeItem(SESSION_KEY);
    showSession();
    loadTrips();
    tripsSection.hidden = true;
})

showSession();

loginForm.addEventListener("submit", async (event) => {
    tripsSection.hidden = false;
    event.preventDefault();

    loginError.hidden = true;

    const email = document.getElementById("email").value;
    const password = document.getElementById("password").value;

    let response;
    try{
        response = await fetch(API_URL + "/auth/login", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({email: email, password: password})
        });
    }catch(error){
        showLoginError("A API não respondeu.");
        return;
    }

    const text = await response.text();

    if (response.status === 401) {
        showLoginError("E-mail ou Senha incorretos.");
        return;
    }

    if (!response.ok) {
        showLoginError("Não foi possível entrar (erro "+ response.status+").");
        return
    }

    sessionStorage.setItem(SESSION_KEY, text);

    showSession();
    loadTrips();
})

async function loadTrips(){
    tripsMessage.textContent = "Carregando viagens...";

    let response;
    try{
        response = await fetch(API_URL + "/trips");
    }catch(error){
        tripsMessage.textContent = "A API não respondeu.";
        return;
    }

    if (response.status === 404) {
        tripsMessage.textContent = "Nenhuma viagem foi cadastrada ainda.";
        return;
    }

    if (!response.ok) {
        tripsMessage.textContent = "Não foi possível carregar as viagens (erro "+ response.status+").";
        return
    }

    const trips = await response.json();
    tripsMessage.textContent = "";
    renderTrips(trips);
}

function renderTrips(trips){
    const session = getSession();

    tripsList.replaceChildren();

    for (const trip of trips){
        const item = document.createElement("li");

        item.textContent = trip.busCompany + ": " +
                            trip.originCity + " para " + trip.destinationCity +
                            ", saída às " + trip.departureTime.slice(0, 5) +
                            ", " + trip.price.toLocaleString("pt-BR", {style: "currency", currency: "BRL"});

        if (session !== null && session.role === "TRAVELER") {
            const buyButton = document.createElement("button");
            buyButton.type = "button";
            buyButton.textContent = "Comprar";
            buyButton.addEventListener("click", () => buyTicket(trip));
            item.append(buyButton);
        }

        tripsList.append(item);
    }
}

function getSession(){
    const saved = sessionStorage.getItem(SESSION_KEY);

    if (saved === null) {
        return null;
    }

    return JSON.parse(saved);
}

async function buyTicket(trip){
    const session = getSession();
    purchaseMessage.textContent = "";

    if (travelDate.value === ""){
        purchaseMessage.textContent = "Escolha a data da viagem";
        return;
    }

    let response;
    try{
        response = await fetch(API_URL + "/tickets", {
            method: "POST",
            headers: {"Content-Type": "application/json",
                      "Authorization": "Bearer " + session.token},
            body: JSON.stringify({
                traveler_id: session.id,
                trip_code: trip.code,
                departureDate: travelDate.value})
        });
    }catch(error){
        purchaseMessage.textContent = "A API não respondeu.";
        return;
    }

    if (response.status === 401) {
        sessionStorage.removeItem(SESSION_KEY);
        showSession();
        loadTrips();
        showLoginError("Sua sessão expirou. Tente novamente");
        return;
    }

    if (!response.ok) {
        const apiMessage = await readApiMessage(response);
        const reason = apiMessage !== "" ? apiMessage : "Erro :" + response.status;
        purchaseMessage.textContent = "Não foi possível comprar. " + reason;
        return;
    }

    const ticket = await response.json();
    purchaseMessage.textContent = "Passagem comprada! Código: " + ticket.code;
}

async function readApiMessage(response){
    const text = await response.text();

    if(text === ""){
        return "";
    }

    try{
        const data = JSON.parse(text);
        return data.Message || "";
    }catch(error){
        return "";
    }
}