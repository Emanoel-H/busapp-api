const SESSION_KEY = "busapp.session";

const loginSection = document.getElementById("login-section");
const sectionBox = document.getElementById("section");
const sectionInfo = document.getElementById("section-info");

function showSection() {
    const saved = sessionStorage.getItem(SESSION_KEY);

    if (saved === null) {
        sectionBox.hidden = true;
        loginSection.hidden = false;
        return;
    }

    const session = JSON.parse(saved);
    sectionInfo.textContent = session.email + " (" + session.role + ")";
    sectionBox.hidden = false;
    loginSection.hidden = true;
}

showSection();

const loginForm = document.getElementById("login-form");

loginForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const email = document.getElementById("email").value;
    const password = document.getElementById("password").value;

    const response = await fetch("http://localhost:8080/auth/login", {
        method: "POST",
        headers: {"Content-Type": "application/json"},
        body: JSON.stringify({email: email, password: password})
    });

    console.log(response.status);
    console.log(await response.text());
})