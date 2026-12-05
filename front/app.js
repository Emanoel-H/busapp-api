const loginSection = document.getElementById("login-section");
loginSection.hidden = false;

const loginForm = document.getElementById("login-form");

loginForm.addEventListener("submit", (event) => {
    event.preventDefault();
    console.log("Formulário enviado!");
})