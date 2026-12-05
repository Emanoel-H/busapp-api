const loginSection = document.getElementById("login-section");
loginSection.hidden = false;

const loginForm = document.getElementById("login-form");

loginForm.addEventListener("submit", (event) => {
    event.preventDefault();
    const email = document.getElementById("email").value;
    const password = document.getElementById("password").value;
    console.log("Email: " + email + " Tamanho da Senha: " +password.length);
    console.log("Formulário enviado!");
})