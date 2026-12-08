const state = {
    token: sessionStorage.getItem("paypulse_token") || null,
    user: JSON.parse(sessionStorage.getItem("paypulse_user") || "null"),
    wallets: []
};

const $ = (id) => document.getElementById(id);

function showToast(message, isError = false) {
    const el = $("toast");
    el.textContent = message;
    el.className = `toast ${isError ? "err" : "ok"}`;
    setTimeout(() => el.classList.add("hidden"), 4500);
}

function makeIdempotencyKey(prefix) {
    return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

async function api(path, options = {}) {
    const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
    if (state.token) {
        headers["Authorization"] = `Bearer ${state.token}`;
    }
    const res = await fetch(path, { ...options, headers });
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
        const msg = data.message || `Request failed (${res.status})`;
        throw new Error(msg);
    }
    return data;
}

function setSession(authResponse) {
    state.token = authResponse.token;
    state.user = authResponse.user;
    sessionStorage.setItem("paypulse_token", state.token);
    sessionStorage.setItem("paypulse_user", JSON.stringify(state.user));
    renderSession();
}

function clearSession() {
    state.token = null;
    state.user = null;
    state.wallets = [];
    sessionStorage.removeItem("paypulse_token");
    sessionStorage.removeItem("paypulse_user");
    renderSession();
}

async function renderSession() {
    const loggedIn = Boolean(state.token && state.user);
    $("authSection").classList.toggle("hidden", loggedIn);
    $("dashboardSection").classList.toggle("hidden", !loggedIn);
    $("logoutBtn").classList.toggle("hidden", !loggedIn);

    if (loggedIn) {
        $("welcomeUser").textContent = `${state.user.fullName} (${state.user.email})`;
        await refreshDashboard();
    }
}

async function refreshDashboard() {
    try {
        const [wallets, txs, analytics, merchants, webhooks] = await Promise.all([
            api("/api/wallets"),
            api("/api/transactions?page=0&size=10"),
            api("/api/transactions/analytics"),
            api("/api/merchants"),
            api("/api/merchants/webhooks/deliveries")
        ]);

        state.wallets = wallets;
        renderWallets(wallets);
        renderTransactions(txs.content || []);
        renderAnalytics(analytics);
        renderMerchants(merchants);
        renderWebhooks(webhooks);

        if (wallets.length > 0) {
            const activeNum = $("statementWalletSelect").value || wallets[0].walletNumber;
            await loadStatement(activeNum);
        } else {
            $("ledgerTableBody").innerHTML = "";
        }
    } catch (err) {
        showToast(err.message, true);
        if (err.message.includes("401")) {
            clearSession();
        }
    }
}

function renderWallets(wallets) {
    const list = $("walletList");
    list.innerHTML = "";
    const selectors = ["topUpWallet", "transferSource", "merchantSource", "statementWalletSelect"];
    selectors.forEach((id) => {
        const sel = $(id);
        const prev = sel.value;
        sel.innerHTML = "";
        wallets.forEach((w) => {
            const opt = document.createElement("option");
            opt.value = w.walletNumber;
            opt.textContent = `${w.walletNumber} (${w.currency} ${Number(w.balance).toFixed(2)})`;
            sel.appendChild(opt);
        });
        if (prev && wallets.some((w) => w.walletNumber === prev)) {
            sel.value = prev;
        }
    });

    wallets.forEach((w) => {
        const div = document.createElement("div");
        div.className = "wallet-item";
        div.innerHTML = `
            <div>
                <div class="wallet-num">${w.walletNumber}</div>
                <div class="muted">${w.currency} &bull; ${w.status}</div>
            </div>
            <div class="wallet-bal">${w.currency} ${Number(w.balance).toFixed(2)}</div>
        `;
        list.appendChild(div);
    });
}

function renderAnalytics(analytics) {
    $("totalOutgoing").textContent = Number(analytics.totalOutgoing || 0).toFixed(2);
    const box = $("breakdownList");
    box.innerHTML = "";
    (analytics.breakdown || []).forEach((b) => {
        const chip = document.createElement("div");
        chip.className = "chip";
        chip.textContent = `${b.txType}: ${b.count} txns (${Number(b.totalAmount).toFixed(2)})`;
        box.appendChild(chip);
    });
}

function renderMerchants(merchants) {
    const sel = $("merchantCode");
    const prev = sel.value;
    sel.innerHTML = "";
    merchants.forEach((m) => {
        const opt = document.createElement("option");
        opt.value = m.merchantCode;
        opt.textContent = `${m.merchantName} (${m.merchantCode})`;
        sel.appendChild(opt);
    });
    if (prev) sel.value = prev;
}

function renderTransactions(items) {
    const body = $("txTableBody");
    body.innerHTML = "";
    items.forEach((t) => {
        const tr = document.createElement("tr");
        tr.innerHTML = `
            <td><code>${t.referenceId}</code></td>
            <td>${t.txType}</td>
            <td>${Number(t.amount).toFixed(2)} ${t.sourceCurrency}</td>
            <td>${Number(t.exchangeRate).toFixed(4)}</td>
            <td><span class="badge badge-success">${t.status}</span></td>
        `;
        body.appendChild(tr);
    });
}

async function loadStatement(walletNumber) {
    const page = await api(`/api/wallets/${encodeURIComponent(walletNumber)}/statement?page=0&size=10`);
    const body = $("ledgerTableBody");
    body.innerHTML = "";
    (page.content || []).forEach((e) => {
        const cls = e.entryType === "CREDIT" ? "badge-credit" : "badge-debit";
        const tr = document.createElement("tr");
        tr.innerHTML = `
            <td><code>${e.referenceId}</code></td>
            <td><span class="badge ${cls}">${e.entryType}</span></td>
            <td>${Number(e.amount).toFixed(2)}</td>
            <td>${Number(e.balanceAfter).toFixed(2)}</td>
        `;
        body.appendChild(tr);
    });
}

function renderWebhooks(items) {
    const body = $("webhookTableBody");
    body.innerHTML = "";
    items.forEach((d) => {
        const cls = d.deliveryStatus === "DELIVERED" ? "badge-success" : "badge-warn";
        const tr = document.createElement("tr");
        tr.innerHTML = `
            <td><code>${d.referenceId}</code></td>
            <td>${d.merchantCode}</td>
            <td><span class="badge ${cls}">${d.deliveryStatus}</span></td>
            <td>${d.httpStatus ?? "-"}</td>
            <td>${d.responseSummary ?? ""}</td>
        `;
        body.appendChild(tr);
    });
}

// Event Listeners
$("tabLogin").addEventListener("click", () => {
    $("tabLogin").classList.add("active");
    $("tabRegister").classList.remove("active");
    $("loginForm").classList.remove("hidden");
    $("registerForm").classList.add("hidden");
});

$("tabRegister").addEventListener("click", () => {
    $("tabRegister").classList.add("active");
    $("tabLogin").classList.remove("active");
    $("registerForm").classList.remove("hidden");
    $("loginForm").classList.add("hidden");
});

$("loginForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        const res = await api("/api/auth/login", {
            method: "POST",
            body: JSON.stringify({
                email: $("loginEmail").value,
                password: $("loginPassword").value
            })
        });
        setSession(res);
        showToast("Signed in successfully");
    } catch (err) {
        showToast(err.message, true);
    }
});

$("registerForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        const res = await api("/api/auth/register", {
            method: "POST",
            body: JSON.stringify({
                fullName: $("regName").value,
                email: $("regEmail").value,
                phone: $("regPhone").value,
                password: $("regPassword").value
            })
        });
        setSession(res);
        showToast("Account created & default INR wallet provisioned!");
    } catch (err) {
        showToast(err.message, true);
    }
});

$("fetchFxBtn").addEventListener("click", async () => {
    try {
        const from = $("fxFrom").value;
        const to = $("fxTo").value;
        const q = await api(`/api/fx/rate?from=${from}&to=${to}`);
        $("fxResult").textContent = `1 ${q.fromCurrency} = ${q.rate} ${q.toCurrency} (Source: ${q.source})`;
    } catch (err) {
        showToast(err.message, true);
    }
});

$("createWalletForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        await api("/api/wallets", {
            method: "POST",
            body: JSON.stringify({ currency: $("newWalletCurrency").value })
        });
        showToast("New wallet created");
        await refreshDashboard();
    } catch (err) {
        showToast(err.message, true);
    }
});

$("topUpForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        await api("/api/transactions/topup", {
            method: "POST",
            body: JSON.stringify({
                walletNumber: $("topUpWallet").value,
                amount: Number($("topUpAmount").value),
                idempotencyKey: makeIdempotencyKey("TOPUP"),
                description: $("topUpDesc").value
            })
        });
        $("topUpForm").reset();
        showToast("Top-up completed");
        await refreshDashboard();
    } catch (err) {
        showToast(err.message, true);
    }
});

$("transferForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        await api("/api/transactions/transfer", {
            method: "POST",
            body: JSON.stringify({
                sourceWalletNumber: $("transferSource").value,
                targetWalletNumber: $("transferTarget").value,
                amount: Number($("transferAmount").value),
                idempotencyKey: makeIdempotencyKey("P2P"),
                description: $("transferDesc").value
            })
        });
        $("transferForm").reset();
        showToast("Transfer completed");
        await refreshDashboard();
    } catch (err) {
        showToast(err.message, true);
    }
});

$("merchantForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    try {
        await api("/api/transactions/merchant-pay", {
            method: "POST",
            body: JSON.stringify({
                sourceWalletNumber: $("merchantSource").value,
                merchantCode: $("merchantCode").value,
                amount: Number($("merchantAmount").value),
                idempotencyKey: makeIdempotencyKey("MERCH"),
                description: $("merchantDesc").value
            })
        });
        $("merchantForm").reset();
        showToast("Merchant payment processed & webhook queued");
        setTimeout(refreshDashboard, 600);
    } catch (err) {
        showToast(err.message, true);
    }
});

$("statementWalletSelect").addEventListener("change", (e) => {
    loadStatement(e.target.value).catch((err) => showToast(err.message, true));
});

$("refreshBtn").addEventListener("click", refreshDashboard);
$("logoutBtn").addEventListener("click", clearSession);

renderSession();
