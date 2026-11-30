// Automatically select the correct backend
const API_URL =
    window.location.hostname === "localhost" ||
    window.location.hostname === "127.0.0.1"
        ? "http://localhost:8080"
        : "https://artvault-production-428cc489.up.railway.app";

// Get registration form
const registerForm = document.getElementById("registerForm");

if (registerForm) {

    registerForm.addEventListener("submit", async function (event) {

        event.preventDefault();

        const username = document.getElementById("username").value.trim();
        const email = document.getElementById("email").value.trim();
        const password = document.getElementById("password").value;
        const confirmPassword = document.getElementById("confirmPassword").value;
        const upiTransactionId =
            document.getElementById("upiTransactionId").value.trim();

        const message = document.getElementById("formMessage");
        const submitButton = registerForm.querySelector('button[type="submit"]');

        // Validate fields
        if (!username || !email || !password ||
            !confirmPassword || !upiTransactionId) {

            message.textContent = "Please fill in all fields.";
            return;
        }

        if (username.length < 3 || username.length > 30) {
            message.textContent =
                "Username must contain between 3 and 30 characters.";
            return;
        }

        if (password.length < 8) {
            message.textContent =
                "Password must contain at least 8 characters.";
            return;
        }

        if (password !== confirmPassword) {
            message.textContent = "Passwords do not match.";
            return;
        }

        if (new TextEncoder().encode(password).length > 72) {
            message.textContent =
                "Password is too long. Please use a shorter password.";
            return;
        }

        if (upiTransactionId.length < 4) {
            message.textContent =
                "Please enter a valid UPI transaction ID.";
            return;
        }

        message.textContent = "Submitting your payment request...";
        submitButton.disabled = true;

        try {

            const response = await fetch(
                `${API_URL}/api/payments/request`,
                {
                    method: "POST",
                    headers: {
                        "Content-Type": "application/json"
                    },
                    credentials: "include",

                    body: JSON.stringify({
                        username: username,
                        email: email,
                        password: password,
                        upiTransactionId: upiTransactionId
                    })
                }
            );

            const responseText = await response.text();

            let data = {};

            try {
                data = JSON.parse(responseText);
            } catch (error) {
                console.error("Server response:", responseText);
            }

            if (!response.ok) {
                throw new Error(
                    data.detail ||
                    data.message ||
                    data.error ||
                    data.title ||
                    `Request failed. Server returned ${response.status}.`
                );
            }

            message.textContent =
                "Payment request submitted! Your account will be created after admin verifies your ₹20 payment.";

            registerForm.reset();

        } catch (error) {

            console.error("Payment request error:", error);

            message.textContent =
                error.message || "Cannot connect to the server.";

        } finally {

            submitButton.disabled = false;

        }

    });

}