document.addEventListener("DOMContentLoaded", () => {
    const form = document.getElementById("loginForm");
    const errorBox = document.getElementById("loginError");

    if (!form) return;

    form.addEventListener("submit", async (e) => {
        e.preventDefault();
        ocultarError();

        const username = document.getElementById("username")?.value?.trim();
        const password = document.getElementById("password")?.value || "";

        if (!username || !password) {
            mostrarError("Ingresa usuario y contraseña.");
            return;
        }

        try {
            const res = await fetch("/api/auth/login", {
                method: "POST",
                headers: {
                    "Content-Type": "application/json"
                },
                credentials: "include",
                body: JSON.stringify({ username, password })
            });

            const text = await res.text();
            let data = null;

            try {
                data = text ? JSON.parse(text) : null;
            } catch {
                data = null;
            }

            if (!res.ok) {
                // El backend responde los errores de negocio como texto plano
                // ("Usuario o contraseña incorrectos", "La cuenta esta bloqueada...")
                throw new Error(
                    data?.message ||
                    data?.error ||
                    (data === null && text ? text : null) ||
                    `Error ${res.status}: no se pudo iniciar sesión`
                );
            }

            sessionStorage.setItem("sesionUsuario", JSON.stringify(data));
            window.location.href = "/index";

        } catch (err) {
            console.error("Error login:", err);
            mostrarError(err.message || "Usuario o contraseña incorrectos.");
        }
    });

    function mostrarError(msg) {
        if (!errorBox) return;
        errorBox.textContent = msg;
        errorBox.classList.remove("d-none");
    }

    function ocultarError() {
        if (!errorBox) return;
        errorBox.textContent = "";
        errorBox.classList.add("d-none");
    }
});

document.addEventListener("DOMContentLoaded", function() {
    const togglePasswordBtn = document.getElementById('togglePasswordBtn');
    const passwordInput = document.getElementById('password');
    const toggleIcon = document.getElementById('toggleIcon');

    togglePasswordBtn.addEventListener('click', function () {

        const isPassword = passwordInput.getAttribute('type') === 'password';


        passwordInput.setAttribute('type', isPassword ? 'text' : 'password');


        if (isPassword) {
            toggleIcon.classList.remove('bi-eye-fill');
            toggleIcon.classList.add('bi-eye-slash-fill');
        } else {
            toggleIcon.classList.remove('bi-eye-slash-fill');
            toggleIcon.classList.add('bi-eye-fill');
        }
    });
});