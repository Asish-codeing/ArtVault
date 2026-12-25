const API_URL =
    window.location.hostname === "localhost" ||
    window.location.hostname === "127.0.0.1"
        ? "http://localhost:8080"
        : "https://artvault-backend-w0nl.onrender.com";
const isAndroidApp = new URLSearchParams(window.location.search).get("source") === "android";
const loginPage = isAndroidApp ? "android.html?source=android" : "login.html";
const dashboardPage = isAndroidApp ? "dashboard.html?source=android" : "dashboard.html";

if (isAndroidApp) {
    document.getElementById("payments")?.setAttribute("hidden", "");
    document.querySelector('a[href="#payments"]')?.setAttribute("hidden", "");
}
// =====================================
// ELEMENTS
// =====================================

// USER ELEMENTS
const usersTable = document.getElementById("usersTable");
const totalUsers = document.getElementById("totalUsers");
const userSearch = document.getElementById("userSearch");

// DRAWING ELEMENTS
const drawingsTable = document.getElementById("drawingsTable");
const totalDrawings = document.getElementById("totalDrawings");
const drawingSearch = document.getElementById("drawingSearch");
const refreshDrawingsButton = document.getElementById("refreshDrawings");

// ACTIVITY ELEMENTS
const activitiesTable = document.getElementById("activitiesTable");
const refreshActivitiesButton = document.getElementById("refreshActivities");

// PAYMENT APPROVAL ELEMENTS
const paymentsTable = document.getElementById("paymentsTable");
const refreshPaymentsButton = document.getElementById("refreshPayments");
let allPaymentRequests = [];
// LOGOUT
const logoutButton = document.getElementById("logoutButton");

let allUsers = [];
let isSuperAdmin = false;

async function loadOwnerPermissions() {
    try {
        const response = await fetch(`${API_URL}/api/admin/status`, { credentials: "include" });
        if (!response.ok) return false;
        const status = await response.json();
        isSuperAdmin = status.isOwner === true;
        return isSuperAdmin;
    } catch (error) {
        console.error("Could not verify owner permissions:", error);
        isSuperAdmin = false;
        return false;
    }
}
let allDrawings = [];
let allActivities = [];


// =====================================
// 1. LOAD ADMIN USERS
// =====================================

async function loadUsers() {

    try {

        const response = await fetch(`${API_URL}/api/admin/users`, {
            method: "GET",
            credentials: "include"
        });

        if (response.status === 401) {
            alert("Please log in first.");
            window.location.href = loginPage;
            return;
        }

        if (response.status === 403) {
            alert("Admin access required!");
            window.location.href = dashboardPage;
            return;
        }

        if (!response.ok) {
            throw new Error("Unable to load users.");
        }

        allUsers = await response.json();
        await loadOwnerPermissions();

        if (totalUsers) {
            totalUsers.textContent = allUsers.length;
        }

        displayUsers(allUsers);

    } catch (error) {

        console.error("User loading error:", error);

        if (usersTable) {
            usersTable.innerHTML = `
                <tr>
                    <td colspan="4">
                        Unable to connect to ArtVault backend.
                    </td>
                </tr>
            `;
        }
    }
}


// =====================================
// 2. DISPLAY USERS
// =====================================

function displayUsers(users) {

    if (!usersTable) return;

    usersTable.innerHTML = "";

    if (users.length === 0) {

        usersTable.innerHTML = `
            <tr>
                <td colspan="4">No users found.</td>
            </tr>
        `;

        return;
    }

    users.forEach(user => {

        const row = document.createElement("tr");

        const idCell = document.createElement("td");
        idCell.textContent = user.id;

        const usernameCell = document.createElement("td");
        usernameCell.textContent = user.username;

        const emailCell = document.createElement("td");
        emailCell.textContent = user.email;

        const roleCell = document.createElement("td");

        if (!isSuperAdmin || user.isOwner === true) {
            roleCell.textContent = user.isOwner === true ? `${user.role} · SUPER ADMIN OWNER` : user.role;
            row.append(idCell, usernameCell, emailCell, roleCell);
            usersTable.appendChild(row);
            return;
        }

        const roleSelect = document.createElement("select");

        ["USER", "ADMIN"].forEach(role => {

            const option = document.createElement("option");

            option.value = role;
            option.textContent = role;

            if (user.role === role) {
                option.selected = true;
            }

            roleSelect.appendChild(option);

        });

        roleSelect.style.padding = "7px";
        roleSelect.style.borderRadius = "6px";
        roleSelect.style.marginRight = "8px";

        // CHANGE ROLE
        roleSelect.addEventListener("change", async function () {

            const oldRole = user.role;
            const newRole = roleSelect.value;

            const confirmed = confirm(
                `Change ${user.username}'s role from ${oldRole} to ${newRole}?`
            );

            if (!confirmed) {
                roleSelect.value = oldRole;
                return;
            }

            roleSelect.disabled = true;

            try {

                const response = await fetch(
                    `${API_URL}/api/admin/users/${user.id}/role`,
                    {
                        method: "PUT",
                        credentials: "include",
                        headers: {
                            "Content-Type": "application/json"
                        },
                        body: JSON.stringify({
                            role: newRole
                        })
                    }
                );

                const result = await response.json().catch(() => ({}));

                if (!response.ok) {
                    throw new Error(
                        result.detail ||
                        result.message ||
                        "Unable to update user role."
                    );
                }

                user.role = newRole;

                alert("User role updated successfully! 🎉");

            } catch (error) {

                console.error("Role update error:", error);

                alert(error.message);

                roleSelect.value = oldRole;

            } finally {

                roleSelect.disabled = false;

            }

        });


        // DELETE USER BUTTON
        const deleteButton = document.createElement("button");

        deleteButton.textContent = "🗑️ Delete";
        deleteButton.type = "button";

        deleteButton.style.padding = "7px 10px";
        deleteButton.style.border = "none";
        deleteButton.style.borderRadius = "6px";
        deleteButton.style.cursor = "pointer";

        // DELETE USER
        deleteButton.addEventListener("click", async function () {

            const confirmed = confirm(
                `Are you sure you want to permanently delete the account "${user.username}"?`
            );

            if (!confirmed) return;

            deleteButton.disabled = true;
            deleteButton.textContent = "Deleting...";

            try {

                const response = await fetch(
                    `${API_URL}/api/admin/users/${user.id}`,
                    {
                        method: "DELETE",
                        credentials: "include"
                    }
                );

                const result = await response.json().catch(() => ({}));

                if (!response.ok) {
                    throw new Error(
                        result.detail ||
                        result.message ||
                        "Unable to delete user."
                    );
                }

                alert("User deleted successfully! 🎉");

                await loadUsers();

            } catch (error) {

                console.error("User deletion error:", error);

                alert(error.message);

                deleteButton.disabled = false;
                deleteButton.textContent = "🗑️ Delete";

            }

        });

        roleCell.appendChild(roleSelect);
        roleCell.appendChild(deleteButton);

        row.append(
            idCell,
            usernameCell,
            emailCell,
            roleCell
        );

        usersTable.appendChild(row);

    });

}


// =====================================
// 3. SEARCH USERS
// =====================================

if (userSearch) {

    userSearch.addEventListener("input", function () {

        const searchText = this.value.toLowerCase().trim();

        const filteredUsers = allUsers.filter(user =>
            (user.username || "").toLowerCase().includes(searchText)
        );

        displayUsers(filteredUsers);

    });

}


// =====================================
// 4. LOAD ALL DRAWINGS
// =====================================

async function loadDrawings() {

    if (!drawingsTable) return;

    drawingsTable.innerHTML = `
        <tr>
            <td colspan="5">Loading drawings...</td>
        </tr>
    `;

    try {

        const response = await fetch(`${API_URL}/api/drawings`, {
            method: "GET",
            credentials: "include"
        });

        if (response.status === 401) {
            alert("Please log in first.");
            window.location.href = loginPage;
            return;
        }

        if (response.status === 403) {
            alert("Admin access required!");
            window.location.href = dashboardPage;
            return;
        }

        if (!response.ok) {
            throw new Error("Unable to load drawings.");
        }

        allDrawings = await response.json();

        if (totalDrawings) {
            totalDrawings.textContent = allDrawings.length;
        }

        displayDrawings(allDrawings);

    } catch (error) {

        console.error("Drawing loading error:", error);

        drawingsTable.innerHTML = `
            <tr>
                <td colspan="5">
                    Unable to load drawings. Please try again.
                </td>
            </tr>
        `;

    }
}


// =====================================
// 5. DISPLAY DRAWINGS
// =====================================

function displayDrawings(drawings) {

    if (!drawingsTable) return;

    drawingsTable.innerHTML = "";

    if (drawings.length === 0) {

        drawingsTable.innerHTML = `
            <tr>
                <td colspan="5">No drawings found.</td>
            </tr>
        `;

        return;
    }

    drawings.forEach(drawing => {

        const row = document.createElement("tr");

        const idCell = document.createElement("td");
        idCell.textContent = drawing.id;

        const imageCell = document.createElement("td");

        const image = document.createElement("img");

        image.src = drawing.imageUrl;
        image.alt = drawing.title || "Artwork";
        image.style.width = "75px";
        image.style.height = "75px";
        image.style.objectFit = "cover";
        image.style.borderRadius = "8px";

        imageCell.appendChild(image);

        const titleCell = document.createElement("td");
        titleCell.textContent = drawing.title || "Untitled";

        const artistCell = document.createElement("td");
        artistCell.textContent =
            drawing.artistUsername || "Unknown Artist";

        const actionCell = document.createElement("td");

        const deleteButton = document.createElement("button");

        deleteButton.textContent = "🗑️ Delete";
        deleteButton.type = "button";
        deleteButton.style.cursor = "pointer";

        deleteButton.addEventListener("click", async function () {

            const confirmed = confirm(
                `Are you sure you want to delete "${drawing.title}"?`
            );

            if (!confirmed) return;

            deleteButton.disabled = true;
            deleteButton.textContent = "Deleting...";

            try {

                const response = await fetch(
                    `${API_URL}/api/drawings/${drawing.id}`,
                    {
                        method: "DELETE",
                        credentials: "include"
                    }
                );

                const result = await response.json().catch(() => ({}));

                if (response.status === 401) {
                    alert("Please log in again.");
                    window.location.href = loginPage;
                    return;
                }

                if (response.status === 403) {
                    throw new Error("Admin permission required.");
                }

                if (!response.ok) {
                    throw new Error(
                        result.detail ||
                        result.message ||
                        "Unable to delete drawing."
                    );
                }

                alert("Drawing deleted successfully! 🎉");

                await loadDrawings();
                await loadActivities();

            } catch (error) {

                console.error("Drawing deletion error:", error);

                alert(error.message);

                deleteButton.disabled = false;
                deleteButton.textContent = "🗑️ Delete";

            }

        });

        actionCell.appendChild(deleteButton);

        row.append(
            idCell,
            imageCell,
            titleCell,
            artistCell,
            actionCell
        );

        drawingsTable.appendChild(row);

    });

}


// =====================================
// 6. SEARCH DRAWINGS
// =====================================

if (drawingSearch) {

    drawingSearch.addEventListener("input", function () {

        const searchText = this.value.toLowerCase().trim();

        const filteredDrawings = allDrawings.filter(drawing => {

            const title = (drawing.title || "").toLowerCase();

            const artist = (drawing.artistUsername || "").toLowerCase();

            return title.includes(searchText) ||
                   artist.includes(searchText);

        });

        displayDrawings(filteredDrawings);

    });

}


// =====================================
// 7. REFRESH DRAWINGS
// =====================================

if (refreshDrawingsButton) {

    refreshDrawingsButton.addEventListener("click", function () {
        loadDrawings();
    });

}


// =====================================
// 8. LOAD ACTIVITY RECORDS
// =====================================

async function loadActivities() {

    if (!activitiesTable) return;

    activitiesTable.innerHTML = `
        <tr>
            <td colspan="5">Loading activities...</td>
        </tr>
    `;

    try {

        const response = await fetch(
            `${API_URL}/api/admin/activities`,
            {
                method: "GET",
                credentials: "include"
            }
        );

        if (response.status === 401) {
            alert("Please log in again.");
            window.location.href = loginPage;
            return;
        }

        if (response.status === 403) {
            alert("Admin access required!");
            window.location.href = dashboardPage;
            return;
        }

        if (!response.ok) {
            throw new Error("Unable to load activity records.");
        }

        allActivities = await response.json();

        displayActivities(allActivities);

    } catch (error) {

        console.error("Activity loading error:", error);

        activitiesTable.innerHTML = `
            <tr>
                <td colspan="5">
                    Unable to load activities. Please try again.
                </td>
            </tr>
        `;

    }

}


// =====================================
// 9. DISPLAY ACTIVITY RECORDS
// =====================================

function displayActivities(activities) {

    if (!activitiesTable) return;

    activitiesTable.innerHTML = "";

    if (activities.length === 0) {

        activitiesTable.innerHTML = `
            <tr>
                <td colspan="5">No activities recorded yet.</td>
            </tr>
        `;

        return;
    }

    activities.forEach(activity => {

        const row = document.createElement("tr");

        const idCell = document.createElement("td");
        idCell.textContent = activity.id ?? "-";

        const usernameCell = document.createElement("td");
        usernameCell.textContent = activity.username || "Unknown User";

        const actionCell = document.createElement("td");
        actionCell.textContent = activity.action || "Unknown Activity";

        const descriptionCell = document.createElement("td");
        descriptionCell.textContent = activity.description || "-";

        const dateCell = document.createElement("td");

        if (activity.createdAt) {

            const date = new Date(activity.createdAt);

            dateCell.textContent = isNaN(date.getTime())
                ? activity.createdAt
                : date.toLocaleString();

        } else {

            dateCell.textContent = "-";

        }

        row.append(
            idCell,
            usernameCell,
            actionCell,
            descriptionCell,
            dateCell
        );

        activitiesTable.appendChild(row);

    });

}


// =====================================
// 10. REFRESH ACTIVITIES
// =====================================

if (refreshActivitiesButton) {

    refreshActivitiesButton.addEventListener("click", function () {
        loadActivities();
    });

}


// =====================================
// FREE FIRE TOURNAMENT REGISTRATIONS
// =====================================
const freeFireTable = document.getElementById("freeFireRegistrationsTable");
const refreshFreeFireButton = document.getElementById("refreshFreeFireRegistrations");

async function loadFreeFireRegistrations() {
    if (!freeFireTable) return;
    freeFireTable.innerHTML = '<tr><td colspan="9">Loading tournament registrations...</td></tr>';

    try {
        const response = await fetch(`${API_URL}/api/tournaments/freefire/admin/registrations`, {
            method: "GET",
            credentials: "include"
        });
        const result = await response.json().catch(() => ({}));
        if (response.status === 401) {
            alert("Please log in again.");
            window.location.href = loginPage;
            return;
        }
        if (response.status === 403) {
            alert("Admin access required.");
            window.location.href = dashboardPage;
            return;
        }
        if (!response.ok) {
            throw new Error(result.detail || result.message || "Unable to load tournament registrations.");
        }
        displayFreeFireRegistrations(Array.isArray(result) ? result : []);
    } catch (error) {
        console.error("Free Fire registration loading error:", error);
        freeFireTable.innerHTML = '<tr><td colspan="9">Unable to load tournament registrations. Please refresh.</td></tr>';
    }
}

function displayFreeFireRegistrations(registrations) {
    if (!freeFireTable) return;
    freeFireTable.replaceChildren();

    if (!registrations.length) {
        freeFireTable.innerHTML = '<tr><td colspan="9">No tournament registrations found.</td></tr>';
        return;
    }

    registrations.forEach(registration => {
        const row = document.createElement("tr");
        const values = [
            registration.id ?? "-",
            registration.leaderGameName || "-",
            registration.leaderEmail || "-",
            [registration.memberTwoId, registration.memberThreeId, registration.memberFourId].filter(Boolean).join(" / "),
            registration.upiTransactionId || "-",
            registration.amount != null ? `₹${registration.amount}` : "-",
            registration.status || "-",
            registration.submittedAt ? new Date(registration.submittedAt).toLocaleString() : "-"
        ];
        values.forEach(value => {
            const cell = document.createElement("td");
            cell.textContent = String(value);
            row.appendChild(cell);
        });

        const actionCell = document.createElement("td");
        const status = String(registration.status || "").toUpperCase();

        if (status === "APPROVED") {
            const resendButton = document.createElement("button");
            resendButton.type = "button";
            resendButton.textContent = "✉️ Resend email";
            resendButton.style.marginRight = "6px";
            resendButton.addEventListener("click", async () => {
                if (!confirm(`Resend the approval confirmation to ${registration.leaderEmail}?`)) return;
                resendButton.disabled = true;
                resendButton.textContent = "Sending...";
                try {
                    const response = await fetch(`${API_URL}/api/tournaments/freefire/admin/${registration.id}/resend-confirmation`, {
                        method: "POST",
                        credentials: "include"
                    });
                    const result = await response.json().catch(() => ({}));
                    if (!response.ok) throw new Error(result.detail || result.message || "Unable to resend confirmation.");
                    alert("Confirmation email request accepted. Check Render application logs and the recipient inbox.");
                    await loadFreeFireRegistrations();
                } catch (error) {
                    console.error("Confirmation resend error:", error);
                    alert(error.message);
                    resendButton.disabled = false;
                    resendButton.textContent = "✉️ Resend email";
                }
            });
            actionCell.appendChild(resendButton);
        }

        const deleteButton = document.createElement("button");
        deleteButton.type = "button";
        deleteButton.textContent = "🗑️ Delete";
        deleteButton.addEventListener("click", async () => {
            const confirmed = confirm(
                `Permanently delete Free Fire registration #${registration.id} for ${registration.leaderGameName}?\n\nThis removes the tournament registration record and cannot be undone.`
            );
            if (!confirmed) return;
            deleteButton.disabled = true;
            deleteButton.textContent = "Deleting...";
            try {
                const response = await fetch(`${API_URL}/api/tournaments/freefire/admin/${registration.id}`, {
                    method: "DELETE",
                    credentials: "include"
                });
                const result = await response.json().catch(() => ({}));
                if (!response.ok) throw new Error(result.detail || result.message || "Unable to delete registration.");
                alert("Tournament registration deleted.");
                await loadFreeFireRegistrations();
            } catch (error) {
                console.error("Tournament registration deletion error:", error);
                alert(error.message);
                deleteButton.disabled = false;
                deleteButton.textContent = "🗑️ Delete";
            }
        });
        actionCell.appendChild(deleteButton);
        row.appendChild(actionCell);
        freeFireTable.appendChild(row);
    });
}

if (refreshFreeFireButton) {
    refreshFreeFireButton.addEventListener("click", loadFreeFireRegistrations);
}


// =====================================
// 11. PAYMENT REQUESTS
// =====================================

async function loadPaymentRequests() {
    if (!paymentsTable) return;

    paymentsTable.innerHTML = `
        <tr>
            <td colspan="7">Loading payment requests...</td>
        </tr>
    `;

    try {
        const response = await fetch(
            `${API_URL}/api/payments/admin/requests`,
            {
                method: "GET",
                credentials: "include"
            }
        );

        if (response.status === 401) {
            alert("Please log in again.");
            window.location.href = loginPage;
            return;
        }

        if (response.status === 403) {
            alert("Admin access required!");
            window.location.href = dashboardPage;
            return;
        }

        const result = await response.json().catch(() => []);

        if (!response.ok) {
            throw new Error(
                result.detail ||
                result.message ||
                "Unable to load payment requests."
            );
        }

        allPaymentRequests = Array.isArray(result) ? result : [];

        displayPaymentRequests(allPaymentRequests);

    } catch (error) {
        console.error("Payment request loading error:", error);

        paymentsTable.innerHTML = `
            <tr>
                <td colspan="7">
                    Unable to load payment requests. Please try again.
                </td>
            </tr>
        `;
    }
}


// =====================================
// DISPLAY PAYMENT REQUESTS
// =====================================

function displayPaymentRequests(requests) {
    if (!paymentsTable) return;

    paymentsTable.replaceChildren();

    if (!requests.length) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");

        cell.colSpan = 7;
        cell.textContent = "No payment requests found.";

        row.appendChild(cell);
        paymentsTable.appendChild(row);

        return;
    }

    requests.forEach(request => {
        const row = document.createElement("tr");

        const values = [
            request.id ?? "-",
            request.username || "-",
            request.email || "-",
            request.amount != null ? `₹${request.amount}` : "₹20.00",
            request.upiTransactionId || "-",
            request.status || "-"
        ];

        values.forEach(value => {
            const cell = document.createElement("td");
            cell.textContent = String(value);
            row.appendChild(cell);
        });

        const actionCell = document.createElement("td");

        const status = String(request.status || "").toUpperCase();

        if (status === "PENDING") {

            // APPROVE BUTTON
            const approveButton = document.createElement("button");

            approveButton.type = "button";
            approveButton.textContent = "Approve";
            approveButton.style.marginRight = "6px";

            // REJECT BUTTON
            const rejectButton = document.createElement("button");

            rejectButton.type = "button";
            rejectButton.textContent = "Reject";


            // APPROVE PAYMENT
            approveButton.addEventListener("click", async () => {

                const verified = confirm(
                    `Before approving ${request.username}, independently check your FamApp transaction history.\n\n` +
                    `Confirm that you received exactly ₹20 and that the transaction/reference matches:\n` +
                    `${request.upiTransactionId}\n\n` +
                    `Do NOT approve based only on a screenshot or the user's claim.\n\n` +
                    `Have you personally verified the payment in FamApp?`
                );

                if (!verified) return;

                approveButton.disabled = true;
                rejectButton.disabled = true;

                try {
                    const response = await fetch(
                        `${API_URL}/api/payments/admin/${request.id}/approve`,
                        {
                            method: "POST",
                            credentials: "include"
                        }
                    );

                    const result = await response.json().catch(() => ({}));

                    if (!response.ok) {
                        throw new Error(
                            result.detail ||
                            result.message ||
                            "Unable to approve payment request."
                        );
                    }

                    alert(
                        result.message ||
                        "Payment verified and account approved."
                    );

                    await loadPaymentRequests();
                    await loadUsers();
                    await loadActivities();

                } catch (error) {
                    console.error("Payment approval error:", error);

                    alert(error.message);

                    approveButton.disabled = false;
                    rejectButton.disabled = false;
                }
            });


            // REJECT PAYMENT
            rejectButton.addEventListener("click", async () => {

                const confirmed = confirm(
                    `Reject the payment request from ${request.username}?\n\n` +
                    `Only reject after checking the payment details or if the request is invalid.`
                );

                if (!confirmed) return;

                approveButton.disabled = true;
                rejectButton.disabled = true;

                try {
                    const response = await fetch(
                        `${API_URL}/api/payments/admin/${request.id}/reject`,
                        {
                            method: "POST",
                            credentials: "include"
                        }
                    );

                    const result = await response.json().catch(() => ({}));

                    if (!response.ok) {
                        throw new Error(
                            result.detail ||
                            result.message ||
                            "Unable to reject payment request."
                        );
                    }

                    alert(
                        result.message ||
                        "Payment request rejected."
                    );

                    await loadPaymentRequests();

                } catch (error) {
                    console.error("Payment rejection error:", error);

                    alert(error.message);

                    approveButton.disabled = false;
                    rejectButton.disabled = false;
                }
            });

            actionCell.append(approveButton, rejectButton);

        } else {
            actionCell.textContent = "No action available";
        }

        row.appendChild(actionCell);
        paymentsTable.appendChild(row);
    });
}


// =====================================
// 11. PAYMENT REQUESTS
// =====================================

async function loadPaymentRequests() {
    if (!paymentsTable) return;

    paymentsTable.innerHTML = `
        <tr>
            <td colspan="7">Loading payment requests...</td>
        </tr>
    `;

    try {
        const response = await fetch(
            `${API_URL}/api/payments/admin/requests`,
            {
                method: "GET",
                credentials: "include"
            }
        );

        if (response.status === 401) {
            alert("Please log in again.");
            window.location.href = loginPage;
            return;
        }

        if (response.status === 403) {
            alert("Admin access required!");
            window.location.href = dashboardPage;
            return;
        }

        const result = await response.json().catch(() => []);

        if (!response.ok) {
            throw new Error(
                result.detail ||
                result.message ||
                "Unable to load payment requests."
            );
        }

        allPaymentRequests = Array.isArray(result) ? result : [];

        displayPaymentRequests(allPaymentRequests);

    } catch (error) {
        console.error("Payment request loading error:", error);

        paymentsTable.innerHTML = `
            <tr>
                <td colspan="7">
                    Unable to load payment requests. Please try again.
                </td>
            </tr>
        `;
    }
}


// =====================================
// DISPLAY PAYMENT REQUESTS
// =====================================

function displayPaymentRequests(requests) {
    if (!paymentsTable) return;

    paymentsTable.replaceChildren();

    if (!requests.length) {
        const row = document.createElement("tr");
        const cell = document.createElement("td");

        cell.colSpan = 7;
        cell.textContent = "No payment requests found.";

        row.appendChild(cell);
        paymentsTable.appendChild(row);

        return;
    }

    requests.forEach(request => {
        const row = document.createElement("tr");

        const values = [
            request.id ?? "-",
            request.username || "-",
            request.email || "-",
            request.amount != null ? `₹${request.amount}` : "₹20.00",
            request.upiTransactionId || "-",
            request.status || "-"
        ];

        values.forEach(value => {
            const cell = document.createElement("td");
            cell.textContent = String(value);
            row.appendChild(cell);
        });

        const actionCell = document.createElement("td");

        const status = String(request.status || "").toUpperCase();

        if (status === "PENDING") {

            // APPROVE BUTTON
            const approveButton = document.createElement("button");

            approveButton.type = "button";
            approveButton.textContent = "Approve";
            approveButton.style.marginRight = "6px";

            // REJECT BUTTON
            const rejectButton = document.createElement("button");

            rejectButton.type = "button";
            rejectButton.textContent = "Reject";


            // APPROVE PAYMENT
            approveButton.addEventListener("click", async () => {

                const verified = confirm(
                    `Before approving ${request.username}, independently check your FamApp transaction history.\n\n` +
                    `Confirm that you received exactly ₹20 and that the transaction/reference matches:\n` +
                    `${request.upiTransactionId}\n\n` +
                    `Do NOT approve based only on a screenshot or the user's claim.\n\n` +
                    `Have you personally verified the payment in FamApp?`
                );

                if (!verified) return;

                approveButton.disabled = true;
                rejectButton.disabled = true;

                try {
                    const response = await fetch(
                        `${API_URL}/api/payments/admin/${request.id}/approve`,
                        {
                            method: "POST",
                            credentials: "include"
                        }
                    );

                    const result = await response.json().catch(() => ({}));

                    if (!response.ok) {
                        throw new Error(
                            result.detail ||
                            result.message ||
                            "Unable to approve payment request."
                        );
                    }

                    alert(
                        result.message ||
                        "Payment verified and account approved."
                    );

                    await loadPaymentRequests();
                    await loadUsers();
                    await loadActivities();

                } catch (error) {
                    console.error("Payment approval error:", error);

                    alert(error.message);

                    approveButton.disabled = false;
                    rejectButton.disabled = false;
                }
            });


            // REJECT PAYMENT
            rejectButton.addEventListener("click", async () => {

                const confirmed = confirm(
                    `Reject the payment request from ${request.username}?\n\n` +
                    `Only reject after checking the payment details or if the request is invalid.`
                );

                if (!confirmed) return;

                approveButton.disabled = true;
                rejectButton.disabled = true;

                try {
                    const response = await fetch(
                        `${API_URL}/api/payments/admin/${request.id}/reject`,
                        {
                            method: "POST",
                            credentials: "include"
                        }
                    );

                    const result = await response.json().catch(() => ({}));

                    if (!response.ok) {
                        throw new Error(
                            result.detail ||
                            result.message ||
                            "Unable to reject payment request."
                        );
                    }

                    alert(
                        result.message ||
                        "Payment request rejected."
                    );

                    await loadPaymentRequests();

                } catch (error) {
                    console.error("Payment rejection error:", error);

                    alert(error.message);

                    approveButton.disabled = false;
                    rejectButton.disabled = false;
                }
            });

            actionCell.append(approveButton, rejectButton);

        } else {
            actionCell.textContent = "No action available";
        }

        row.appendChild(actionCell);
        paymentsTable.appendChild(row);
    });
}


// =====================================
// REFRESH PAYMENT REQUESTS
// =====================================

if (refreshPaymentsButton) {
    refreshPaymentsButton.addEventListener(
        "click",
        loadPaymentRequests
    );
}

// =====================================
// 11. ADMIN LOGOUT
// =====================================

if (logoutButton) {

    logoutButton.addEventListener("click", async function () {

        try {

            const response = await fetch(`${API_URL}/api/auth/logout`, {
                method: "POST",
                credentials: "include"
            });

            if (!response.ok) {
                throw new Error("Logout failed.");
            }

            window.location.href = loginPage;

        } catch (error) {

            console.error("Logout error:", error);

            alert("Unable to log out. Please try again.");

        }

    });

}


// =====================================
// 12. START ADMIN DASHBOARD
// =====================================

loadUsers();
loadDrawings();
loadActivities();
loadFreeFireRegistrations();
if (!isAndroidApp) {
    loadPaymentRequests();
}