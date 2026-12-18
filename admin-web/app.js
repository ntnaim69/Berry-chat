import { initializeApp, deleteApp, getApps } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  deleteField,
  doc,
  getDoc,
  getDocs,
  limit,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";

const PROJECT_ID = "gen-lang-client-0923745394";
const AUTH_DOMAIN = "gen-lang-client-0923745394.firebaseapp.com";
const DATABASE_ID = "ai-studio-android-nexuspan-ec107f7d-b6f5-47e8-9c45-a78c05d22c1a";
const AUTHORIZED_ADMIN_EMAIL = "ntnaim34@gmail.com";
const STORAGE_KEY = "berry_admin_firebase_web_config_v1";

const DEFAULT_CONFIG = Object.freeze({
  facebookUrl: "https://www.facebook.com/NAIM.ALWAYS.ON.FIRE",
  instagramUrl: "https://www.instagram.com/naim2007nn",
  tiktokUrl: "https://www.tiktok.com/@nobita_always_on_fire",
  youtubeUrl: "https://youtube.com/@nobitaincomezone",
  telegramUrl: "https://t.me/NAIM2007N",
  whatsappNumber: "+8801710498589",
  messengerUrl: "https://m.me/NAIM10N",
  apkDownloadUrl: "",
  announcement: "",
});

const HTTPS_RE = /^https:\/\/[^\s]+$/;
const BASE64_RE = /^[A-Za-z0-9+/=\s]+$/;

const $ = (id) => document.getElementById(id);

const state = {
  app: null,
  auth: null,
  db: null,
  user: null,
  configDocExists: false,
  users: [],
  usingInjectedConfig: false,
  toastTimer: null,
  unsubAuth: null,
  pendingBanUser: null,
};

function showView(viewId) {
  for (const id of ["viewLoading", "viewSetup", "viewAuth", "viewDashboard"]) {
    $(id).classList.toggle("hidden", id !== viewId);
  }
}

function showToast(message, isError = false) {
  const el = $("toast");
  el.textContent = message;
  el.classList.toggle("error", isError);
  el.classList.remove("hidden");
  clearTimeout(state.toastTimer);
  state.toastTimer = setTimeout(() => el.classList.add("hidden"), 3400);
}

function setInlineError(id, message) {
  const el = $(id);
  if (message) {
    el.textContent = message;
    el.classList.remove("hidden");
  } else {
    el.textContent = "";
    el.classList.add("hidden");
  }
}

function isValidWebConfig(cfg) {
  return (
    cfg &&
    typeof cfg === "object" &&
    typeof cfg.apiKey === "string" &&
    cfg.apiKey.trim().length >= 16 &&
    typeof cfg.appId === "string" &&
    cfg.appId.trim().length >= 8
  );
}

function normalizeWebConfig(raw) {
  return {
    apiKey: String(raw.apiKey || "").trim(),
    appId: String(raw.appId || "").trim(),
    projectId: String(raw.projectId || PROJECT_ID).trim() || PROJECT_ID,
    authDomain: String(raw.authDomain || AUTH_DOMAIN).trim() || AUTH_DOMAIN,
    ...(raw.storageBucket ? { storageBucket: String(raw.storageBucket).trim() } : {}),
    ...(raw.messagingSenderId ? { messagingSenderId: String(raw.messagingSenderId).trim() } : {}),
  };
}

function parseConfigSnippet(text) {
  const trimmed = (text || "").trim();
  if (!trimmed) return null;
  try {
    const parsed = JSON.parse(trimmed);
    if (parsed && typeof parsed === "object") return parsed;
  } catch {
    // Fall through to safe key-value regex for JS object literal snippets.
  }
  const extract = (key) => {
    const re = new RegExp(`["']?${key}["']?\\s*:\\s*["']([^"']+)["']`);
    const match = trimmed.match(re);
    return match ? match[1].trim() : "";
  };
  return {
    apiKey: extract("apiKey"),
    appId: extract("appId"),
    projectId: extract("projectId"),
    authDomain: extract("authDomain"),
    storageBucket: extract("storageBucket"),
    messagingSenderId: extract("messagingSenderId"),
  };
}

function loadSavedWebConfig() {
  if (isValidWebConfig(window.__BERRY_FIREBASE_CONFIG__)) {
    state.usingInjectedConfig = true;
    return normalizeWebConfig(window.__BERRY_FIREBASE_CONFIG__);
  }
  state.usingInjectedConfig = false;
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    return isValidWebConfig(parsed) ? normalizeWebConfig(parsed) : null;
  } catch {
    return null;
  }
}

function clearSavedWebConfig() {
  try {
    localStorage.removeItem(STORAGE_KEY);
  } catch {
    // Ignore storage failures in restricted contexts.
  }
}

function updateTopbar(user) {
  const badge = $("signedInBadge");
  const signOutBtn = $("btnSignOutTop");
  const cfgBtn = $("btnResetConfigTop");

  cfgBtn.classList.toggle("hidden", !state.app || state.usingInjectedConfig);

  if (user) {
    badge.textContent = user.email || "Signed in";
    badge.classList.remove("hidden");
    signOutBtn.classList.remove("hidden");
  } else {
    badge.textContent = "";
    badge.classList.add("hidden");
    signOutBtn.classList.add("hidden");
  }
}

function openSetupView() {
  $("setupProjectId").value = PROJECT_ID;
  $("setupAuthDomain").value = AUTH_DOMAIN;
  $("setupDatabaseId").value = DATABASE_ID;
  setInlineError("setupError", "");
  updateTopbar(null);
  showView("viewSetup");
}

async function initFirebase(webConfig) {
  showView("viewLoading");
  if (state.unsubAuth) {
    state.unsubAuth();
    state.unsubAuth = null;
  }
  for (const existing of getApps()) {
    await deleteApp(existing);
  }

  state.app = initializeApp(webConfig);
  state.auth = getAuth(state.app);
  state.db = getFirestore(state.app, DATABASE_ID);
  $("btnChangeConfig").classList.toggle("hidden", state.usingInjectedConfig);

  try {
    await getRedirectResult(state.auth);
  } catch (err) {
    setInlineError("authError", formatAuthError(err));
  }

  state.unsubAuth = onAuthStateChanged(state.auth, async (user) => {
    state.user = user;
    updateTopbar(user);

    if (!user) {
      $("authUnauthorizedBox").classList.add("hidden");
      $("btnSwitchAccount").classList.add("hidden");
      $("btnGoogleSignInLabel").textContent = "Continue with Gmail";
      showView("viewAuth");
      return;
    }

    const email = (user.email || "").toLowerCase();
    const isAdmin = email === AUTHORIZED_ADMIN_EMAIL && user.emailVerified === true;

    if (!isAdmin) {
      $("authUnauthorizedText").textContent =
        `Signed in as ${user.email || "unknown account"}. Only verified ${AUTHORIZED_ADMIN_EMAIL} can access this portal.`;
      $("authUnauthorizedBox").classList.remove("hidden");
      $("btnSwitchAccount").classList.remove("hidden");
      $("btnGoogleSignInLabel").textContent = "Switch Gmail Account";
      showView("viewAuth");
      return;
    }

    $("authUnauthorizedBox").classList.add("hidden");
    setInlineError("authError", "");
    showView("viewDashboard");
    await Promise.all([loadAppConfig(), loadUsers()]);
  });
}

function formatAuthError(err) {
  const code = err?.code || "";
  if (code === "auth/unauthorized-domain") {
    return `This domain (${window.location.hostname}) is not authorized in Firebase Console → Authentication → Settings → Authorized domains.`;
  }
  if (code === "auth/invalid-api-key" || code === "auth/api-key-not-valid") {
    return "The saved Firebase Web API key is invalid. Tap 'Change Firebase Config' and check your Web app config.";
  }
  if (code === "auth/popup-closed-by-user" || code === "auth/cancelled-popup-request") {
    return "Sign-in was cancelled.";
  }
  if (code === "auth/network-request-failed") {
    return "Network error. Check your internet connection and try again.";
  }
  return err?.message || "Could not complete Google Sign-In.";
}

async function handleGoogleSignIn() {
  if (!state.auth) return;
  const btn = $("btnGoogleSignIn");
  btn.disabled = true;
  setInlineError("authError", "");

  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });

  try {
    await signInWithPopup(state.auth, provider);
  } catch (err) {
    const code = err?.code || "";
    if (
      code === "auth/popup-blocked" ||
      code === "auth/operation-not-supported-in-this-environment"
    ) {
      try {
        await signInWithRedirect(state.auth, provider);
        return;
      } catch (redirErr) {
        setInlineError("authError", formatAuthError(redirErr));
      }
    } else if (code !== "auth/popup-closed-by-user") {
      setInlineError("authError", formatAuthError(err));
    }
  } finally {
    btn.disabled = false;
  }
}

async function handleSignOut() {
  if (!state.auth) return;
  try {
    await signOut(state.auth);
    showToast("Signed out.");
  } catch (err) {
    showToast(err?.message || "Failed to sign out.", true);
  }
}

function updateAnnouncementCounter() {
  const len = $("cfgAnnouncement").value.length;
  $("announcementCount").textContent = `${len} / 240`;
}

function formatTimestamp(ts) {
  if (!ts || typeof ts.toDate !== "function") return "";
  try {
    return ts.toDate().toLocaleString([], {
      year: "numeric",
      month: "short",
      day: "numeric",
      hour: "2-digit",
      minute: "2-digit",
    });
  } catch {
    return "";
  }
}

async function loadAppConfig() {
  setInlineError("configError", "");
  try {
    const ref = doc(state.db, "appConfig", "public");
    const snap = await getDoc(ref);
    state.configDocExists = snap.exists();
    const data = snap.exists() ? { ...DEFAULT_CONFIG, ...snap.data() } : { ...DEFAULT_CONFIG };

    $("cfgAnnouncement").value = data.announcement || "";
    $("cfgApkUrl").value = data.apkDownloadUrl || "";
    $("cfgFacebook").value = data.facebookUrl || "";
    $("cfgInstagram").value = data.instagramUrl || "";
    $("cfgTiktok").value = data.tiktokUrl || "";
    $("cfgYoutube").value = data.youtubeUrl || "";
    $("cfgTelegram").value = data.telegramUrl || "";
    $("cfgMessenger").value = data.messengerUrl || "";
    $("cfgWhatsapp").value = data.whatsappNumber || "";
    updateAnnouncementCounter();

    $("statApkStatus").textContent = data.apkDownloadUrl ? "Active" : "Not set";
    $("statApkStatus").classList.toggle("online", Boolean(data.apkDownloadUrl));

    const updatedText = snap.exists() ? formatTimestamp(snap.data().updatedAt) : "";
    $("configUpdatedLabel").textContent = updatedText ? `Updated ${updatedText}` : "Using defaults (not saved yet)";
  } catch (err) {
    setInlineError("configError", err?.message || "Could not load app configuration.");
  }
}

async function saveAppConfig(event) {
  event.preventDefault();
  if (!state.user || !state.db) return;
  setInlineError("configError", "");

  const urlFields = [
    ["apkDownloadUrl", "APK Download URL", $("cfgApkUrl").value.trim()],
    ["facebookUrl", "Facebook URL", $("cfgFacebook").value.trim()],
    ["instagramUrl", "Instagram URL", $("cfgInstagram").value.trim()],
    ["tiktokUrl", "TikTok URL", $("cfgTiktok").value.trim()],
    ["youtubeUrl", "YouTube URL", $("cfgYoutube").value.trim()],
    ["telegramUrl", "Telegram URL", $("cfgTelegram").value.trim()],
    ["messengerUrl", "Messenger URL", $("cfgMessenger").value.trim()],
  ];

  for (const [, label, val] of urlFields) {
    if (val.length > 300) {
      setInlineError("configError", `${label} must be 300 characters or fewer.`);
      return;
    }
    if (val !== "" && !HTTPS_RE.test(val)) {
      setInlineError("configError", `${label} must start with https:// (or be empty).`);
      return;
    }
  }

  const whatsappNumber = $("cfgWhatsapp").value.trim();
  const announcement = $("cfgAnnouncement").value.trim();
  if (whatsappNumber.length > 24) {
    setInlineError("configError", "WhatsApp number must be 24 characters or fewer.");
    return;
  }
  if (announcement.length > 240) {
    setInlineError("configError", "Announcement must be 240 characters or fewer.");
    return;
  }

  const payload = {
    facebookUrl: $("cfgFacebook").value.trim(),
    instagramUrl: $("cfgInstagram").value.trim(),
    tiktokUrl: $("cfgTiktok").value.trim(),
    youtubeUrl: $("cfgYoutube").value.trim(),
    telegramUrl: $("cfgTelegram").value.trim(),
    whatsappNumber,
    messengerUrl: $("cfgMessenger").value.trim(),
    apkDownloadUrl: $("cfgApkUrl").value.trim(),
    announcement,
    updatedBy: state.user.uid,
    updatedAt: serverTimestamp(),
  };

  const btn = $("btnSaveConfig");
  btn.disabled = true;
  btn.textContent = "Saving…";

  try {
    const ref = doc(state.db, "appConfig", "public");
    const snap = await getDoc(ref);
    if (snap.exists()) {
      await updateDoc(ref, payload);
    } else {
      await setDoc(ref, { ...payload, createdAt: serverTimestamp() });
    }
    state.configDocExists = true;
    showToast("App config saved & synced.");
    await loadAppConfig();
  } catch (err) {
    setInlineError("configError", err?.message || "Failed to save configuration.");
    showToast("Could not save configuration.", true);
  } finally {
    btn.disabled = false;
    btn.textContent = "Save Changes";
  }
}

async function loadUsers() {
  setInlineError("usersError", "");
  const btn = $("btnRefreshUsers");
  btn.disabled = true;

  try {
    const q = query(collection(state.db, "publicProfiles"), limit(100));
    const snap = await getDocs(q);
    state.users = snap.docs
      .map((d) => ({ id: d.id, ...d.data() }))
      .sort((a, b) => {
        if (Boolean(a.online) !== Boolean(b.online)) return a.online ? -1 : 1;
        return String(a.fullName || "").localeCompare(String(b.fullName || ""));
      });
    updateUserStats();
    renderUsers();
  } catch (err) {
    setInlineError("usersError", err?.message || "Could not load user directory.");
  } finally {
    btn.disabled = false;
  }
}

function updateUserStats() {
  const total = state.users.length;
  const online = state.users.filter((u) => u.online === true).length;
  const hidden = state.users.filter((u) => u.discoverable === false).length;
  const banned = state.users.filter((u) => u.banned === true).length;
  $("statTotalUsers").textContent = String(total);
  $("statOnlineUsers").textContent = String(online);
  $("statHiddenUsers").textContent = String(hidden);
  $("statBannedUsers").textContent = String(banned);
}

function resolveSafePhotoSrc(photoData) {
  if (typeof photoData !== "string") return null;
  const trimmed = photoData.trim();
  if (!trimmed) return null;
  if (HTTPS_RE.test(trimmed)) return trimmed;
  if (trimmed.startsWith("data:image/")) return trimmed;
  if (trimmed.length >= 32 && BASE64_RE.test(trimmed)) {
    return `data:image/jpeg;base64,${trimmed.replace(/\s+/g, "")}`;
  }
  return null;
}

function createAvatarNode(user) {
  const wrap = document.createElement("div");
  wrap.className = "avatar-wrap";

  const initial = (user.fullName || user.username || "B").trim().charAt(0).toUpperCase() || "B";
  const makeFallback = () => {
    const div = document.createElement("div");
    div.className = "avatar-circle";
    div.textContent = initial;
    return div;
  };

  const src = resolveSafePhotoSrc(user.photoData);
  if (src) {
    const img = document.createElement("img");
    img.className = "avatar-circle";
    img.alt = `${user.fullName || "User"} avatar`;
    img.src = src;
    img.addEventListener("error", () => {
      img.replaceWith(makeFallback());
    }, { once: true });
    wrap.appendChild(img);
  } else {
    wrap.appendChild(makeFallback());
  }

  if (user.online === true) {
    const dot = document.createElement("span");
    dot.className = "online-dot";
    dot.title = "Online";
    wrap.appendChild(dot);
  }

  return wrap;
}

function renderUsers() {
  const container = $("usersList");
  container.replaceChildren();

  const term = $("userSearchInput").value.trim().toLowerCase().replace(/^@/, "");
  const filter = $("userFilterSelect").value;

  const filtered = state.users.filter((u) => {
    if (filter === "online" && u.online !== true) return false;
    if (filter === "visible" && u.discoverable !== true) return false;
    if (filter === "hidden" && u.discoverable !== false) return false;
    if (filter === "banned" && u.banned !== true) return false;
    if (!term) return true;
    const name = String(u.fullName || "").toLowerCase();
    const handle = String(u.username || "").toLowerCase();
    return name.includes(term) || handle.includes(term);
  });

  if (filtered.length === 0) {
    const empty = document.createElement("p");
    empty.className = "empty-state";
    empty.textContent = state.users.length === 0
      ? "No user profiles registered yet."
      : "No users match your search filter.";
    container.appendChild(empty);
    return;
  }

  for (const user of filtered) {
    const row = document.createElement("article");
    row.className = "user-row";

    const main = document.createElement("div");
    main.className = "user-row-main";
    main.appendChild(createAvatarNode(user));

    const meta = document.createElement("div");
    meta.className = "user-meta";

    const nameEl = document.createElement("div");
    nameEl.className = "user-name";
    nameEl.textContent = user.fullName || "Berry Member";
    meta.appendChild(nameEl);

    const handleEl = document.createElement("div");
    handleEl.className = "user-handle";
    handleEl.textContent = user.username ? `@${user.username}` : user.id;
    meta.appendChild(handleEl);

    const statusLine = document.createElement("div");
    statusLine.className = "user-status-line";
    const lastSeen = formatTimestamp(user.lastSeen);
    statusLine.textContent = user.online
      ? "Online now"
      : lastSeen ? `Last seen ${lastSeen}` : "Offline";
    meta.appendChild(statusLine);

    const isBanned = user.banned === true;
    if (isBanned && typeof user.banReason === "string" && user.banReason.trim()) {
      const reasonEl = document.createElement("div");
      reasonEl.className = "user-ban-reason";
      reasonEl.textContent = `Reason: ${user.banReason.trim()}`;
      meta.appendChild(reasonEl);
    }

    main.appendChild(meta);
    row.appendChild(main);

    const actions = document.createElement("div");
    actions.className = "user-row-actions";

    if (isBanned) {
      const bannedChip = document.createElement("span");
      bannedChip.className = "status-chip banned";
      bannedChip.textContent = "Banned";
      actions.appendChild(bannedChip);
    }

    const isVisible = user.discoverable !== false;
    const chip = document.createElement("span");
    chip.className = `status-chip ${isVisible ? "visible" : "hidden-chip"}`;
    chip.textContent = isVisible ? "Visible" : "Hidden";
    actions.appendChild(chip);

    const toggleBtn = document.createElement("button");
    toggleBtn.type = "button";
    toggleBtn.className = "btn btn-ghost btn-sm";
    toggleBtn.textContent = isVisible ? "Hide" : "Show";
    toggleBtn.addEventListener("click", () => toggleUserDiscoverable(user, toggleBtn));
    actions.appendChild(toggleBtn);

    if (user.id !== state.user?.uid) {
      const banBtn = document.createElement("button");
      banBtn.type = "button";
      banBtn.className = isBanned ? "btn btn-ghost btn-sm" : "btn btn-danger-soft btn-sm";
      banBtn.textContent = isBanned ? "Unban" : "Ban";
      banBtn.addEventListener("click", () => {
        if (isBanned) {
          updateUserBanStatus(user, false, "", banBtn);
        } else {
          openBanModal(user);
        }
      });
      actions.appendChild(banBtn);
    }

    row.appendChild(actions);
    container.appendChild(row);
  }
}

function openBanModal(user) {
  state.pendingBanUser = user;
  const label = user.username ? `${user.fullName || "User"} (@${user.username})` : (user.fullName || user.id);
  $("banModalTitle").textContent = "Ban User";
  $("banModalSubtitle").textContent = `${label} will be blocked from reading or sending messages until unbanned.`;
  $("banReasonInput").value = "";
  $("banModal").classList.remove("hidden");
  $("banReasonInput").focus();
}

function closeBanModal() {
  state.pendingBanUser = null;
  $("banModal").classList.add("hidden");
  $("banReasonInput").value = "";
  const confirmBtn = $("banModalConfirm");
  confirmBtn.disabled = false;
  confirmBtn.textContent = "Ban User";
}

async function updateUserBanStatus(user, banned, reason, button) {
  if (banned && user.id === state.user?.uid) {
    showToast("You cannot ban your own admin account.", true);
    return;
  }
  const prevLabel = button ? button.textContent : "";
  if (button) {
    button.disabled = true;
    button.textContent = banned ? "Banning…" : "Unbanning…";
  }
  const cleanReason = banned ? String(reason || "").trim().slice(0, 200) : "";
  try {
    const ref = doc(state.db, "publicProfiles", user.id);
    const payload = banned
      ? {
          banned: true,
          bannedAt: serverTimestamp(),
          banReason: cleanReason ? cleanReason : deleteField(),
          updatedAt: serverTimestamp(),
        }
      : {
          banned: false,
          banReason: deleteField(),
          bannedAt: deleteField(),
          updatedAt: serverTimestamp(),
        };
    await updateDoc(ref, payload);
    user.banned = banned;
    if (cleanReason) {
      user.banReason = cleanReason;
    } else {
      delete user.banReason;
    }
    if (banned) closeBanModal();
    updateUserStats();
    renderUsers();
    showToast(`${user.fullName || "User"} has been ${banned ? "banned" : "unbanned"}.`);
  } catch (err) {
    showToast(err?.message || "Failed to update ban status.", true);
    if (button) {
      button.disabled = false;
      button.textContent = prevLabel;
    }
  }
}

async function toggleUserDiscoverable(user, button) {
  const nextVisible = user.discoverable === false;
  button.disabled = true;
  button.textContent = "Updating…";
  try {
    const ref = doc(state.db, "publicProfiles", user.id);
    await updateDoc(ref, {
      discoverable: nextVisible,
      updatedAt: serverTimestamp(),
    });
    user.discoverable = nextVisible;
    updateUserStats();
    renderUsers();
    showToast(`${user.fullName || "User"} is now ${nextVisible ? "visible" : "hidden"} in search.`);
  } catch (err) {
    showToast(err?.message || "Failed to update user visibility.", true);
    button.disabled = false;
    button.textContent = nextVisible ? "Show" : "Hide";
  }
}

function setupEventListeners() {
  $("setupForm").addEventListener("submit", async (e) => {
    e.preventDefault();
    setInlineError("setupError", "");
    const snippet = $("setupSnippet").value.trim();
    const parsed = snippet ? parseConfigSnippet(snippet) : {};
    const apiKey = $("setupApiKey").value.trim() || parsed?.apiKey || "";
    const appId = $("setupAppId").value.trim() || parsed?.appId || "";

    const candidate = normalizeWebConfig({
      ...(parsed || {}),
      apiKey,
      appId,
      projectId: PROJECT_ID,
      authDomain: AUTH_DOMAIN,
    });

    if (!isValidWebConfig(candidate)) {
      setInlineError("setupError", "Please provide a valid Firebase Web API Key and Web App ID.");
      return;
    }

    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(candidate));
    } catch {
      // Proceed for current session even if storage is unavailable.
    }
    state.usingInjectedConfig = false;
    await initFirebase(candidate);
  });

  $("btnGoogleSignIn").addEventListener("click", handleGoogleSignIn);
  $("btnSignOutTop").addEventListener("click", handleSignOut);
  $("btnSwitchAccount").addEventListener("click", handleSignOut);

  const resetConfigHandler = async () => {
    clearSavedWebConfig();
    if (state.auth?.currentUser) {
      await signOut(state.auth).catch(() => {});
    }
    openSetupView();
  };
  $("btnChangeConfig").addEventListener("click", resetConfigHandler);
  $("btnResetConfigTop").addEventListener("click", resetConfigHandler);

  $("cfgAnnouncement").addEventListener("input", updateAnnouncementCounter);
  $("configForm").addEventListener("submit", saveAppConfig);
  $("btnReloadConfig").addEventListener("click", loadAppConfig);
  $("btnRefreshUsers").addEventListener("click", loadUsers);
  $("userSearchInput").addEventListener("input", renderUsers);
  $("userFilterSelect").addEventListener("change", renderUsers);
  $("banModalCancel").addEventListener("click", closeBanModal);
  $("banModal").addEventListener("click", (e) => {
    if (e.target === $("banModal")) closeBanModal();
  });
  $("banModalConfirm").addEventListener("click", () => {
    if (!state.pendingBanUser) return;
    updateUserBanStatus(state.pendingBanUser, true, $("banReasonInput").value, $("banModalConfirm"));
  });

  for (const tab of document.querySelectorAll(".tab")) {
    tab.addEventListener("click", () => {
      for (const t of document.querySelectorAll(".tab")) {
        const active = t === tab;
        t.classList.toggle("active", active);
        t.setAttribute("aria-selected", String(active));
        $(t.dataset.target).classList.toggle("hidden", !active);
      }
    });
  }
}

async function bootstrap() {
  setupEventListeners();
  const cfg = loadSavedWebConfig();
  if (!cfg) {
    openSetupView();
    return;
  }
  try {
    await initFirebase(cfg);
  } catch (err) {
    clearSavedWebConfig();
    openSetupView();
    setInlineError("setupError", err?.message || "Could not initialize Firebase with the saved config.");
  }
}

bootstrap();
