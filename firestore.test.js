const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-nexuspan-ec107f7d-b6f5-47e8-9c45-a78c05d22c1a";
const ALICE = "alice_uid_123";
const BOB = "bob_uid_456";
const EVE = "eve_uid_789";
const CONV_ID = [ALICE, BOB].sort().join("_");

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const past = (ms = 2000) => new Date(Date.now() - ms);

function dbFor(uid, tokenOptions = undefined) {
  const ctx = uid
    ? testEnv.authenticatedContext(uid, tokenOptions)
    : testEnv.unauthenticatedContext();
  return ctx.firestore(DATABASE_ID);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write any collection", async () => {
  const db = dbFor(null);
  await assertFails(db.collection("publicProfiles").doc(ALICE).get());
  await assertFails(db.collection("publicProfiles").where("discoverable", "==", true).limit(10).get());
  await assertFails(db.collection("users").doc(ALICE).get());
  await assertFails(db.collection("conversations").where("memberUids", "array-contains", ALICE).get());
});

test("PublicProfile create, partial update, search query alignment, and ghost field rejection", async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const ts = past(5000);

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE).set({
      uid: ALICE,
      fullName: "Alice Rahman",
      fullNameLower: "alice rahman",
      username: "alice.r",
      bio: "Hello Berry Chat!",
      online: true,
      lastSeen: ts,
      showOnlineStatus: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field / @DocumentId 'id' / cross-user write / future timestamp
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      isVerified: true,
      updatedAt: past(1000),
    })
  );
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE).update({
      bio: "Hijacked",
      updatedAt: past(1000),
    })
  );
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      createdAt: past(500),
      updatedAt: past(500),
    })
  );
  await assertFails(
    bobDb.collection("publicProfiles").doc(BOB).set({
      id: BOB,
      uid: BOB,
      fullName: "Bob",
      fullNameLower: "bob",
      username: "bob_1",
      bio: "",
      online: true,
      lastSeen: ts,
      showOnlineStatus: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Aligned search query succeeds; unfiltered list or limit > 30 fails
  await assertSucceeds(
    bobDb.collection("publicProfiles").where("discoverable", "==", true).limit(30).get()
  );
  await assertFails(bobDb.collection("publicProfiles").get());
  await assertFails(
    bobDb.collection("publicProfiles").where("discoverable", "==", true).limit(50).get()
  );
});

test("Private user PII document is strictly owner-only", async () => {
  const aliceDb = dbFor(ALICE);
  const eveDb = dbFor(EVE);
  const ts = past(4000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      uid: ALICE,
      email: "alice@example.com",
      phone: "+8801700000000",
      notifyMessages: true,
      readReceipts: true,
      darkMode: false,
      rememberSession: true,
      blockedUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE).get());
  await assertFails(eveDb.collection("users").doc(ALICE).get());
  await assertFails(eveDb.collection("users").get());
  await assertFails(aliceDb.collection("users").get());
});

test("Conversations and messages enforce strict 2-member isolation", async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const eveDb = dbFor(EVE);
  const ts = past(6000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).set({
      memberUids: [ALICE, BOB],
      lastMessageText: "Hi Bob!",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE,
      lastMessageAt: ts,
      unreadBy: { [ALICE]: 0, [BOB]: 1 },
      typingBy: { [ALICE]: false, [BOB]: false },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).collection("messages").doc("msg_1").set({
      conversationId: CONV_ID,
      memberUids: [ALICE, BOB],
      senderUid: ALICE,
      messageType: "TEXT",
      text: "Hi Bob!",
      forwarded: false,
      edited: false,
      deleted: false,
      reactions: {},
      deliveredTo: [ALICE],
      seenBy: [ALICE],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped list queries succeed for members
  await assertSucceeds(bobDb.collection("conversations").where("memberUids", "array-contains", BOB).get());
  await assertSucceeds(
    bobDb.collection("conversations").doc(CONV_ID).collection("messages").where("memberUids", "array-contains", BOB).get()
  );

  // Eve cannot read, list, or inject into Alice-Bob conversation
  await assertFails(eveDb.collection("conversations").doc(CONV_ID).get());
  await assertFails(eveDb.collection("conversations").get());
  await assertFails(eveDb.collection("conversations").doc(CONV_ID).collection("messages").doc("msg_1").get());
  await assertFails(
    eveDb.collection("conversations").doc(CONV_ID).collection("messages").doc("msg_2").set({
      conversationId: CONV_ID,
      memberUids: [ALICE, BOB],
      senderUid: EVE,
      messageType: "TEXT",
      text: "Intruder",
      forwarded: false,
      edited: false,
      deleted: false,
      reactions: {},
      deliveredTo: [EVE],
      seenBy: [EVE],
      createdAt: past(1000),
      updatedAt: past(1000),
    })
  );

  // Bob can react and mark seen, but cannot edit Alice's text
  await assertSucceeds(
    bobDb.collection("conversations").doc(CONV_ID).collection("messages").doc("msg_1").update({
      reactions: { [BOB]: "❤️" },
      updatedAt: past(1000),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(CONV_ID).collection("messages").doc("msg_1").update({
      text: "Tampered",
      edited: true,
      updatedAt: past(900),
    })
  );

  // Alice can edit, then unsend; editing after unsend is blocked
  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).collection("messages").doc("msg_1").update({
      text: "Hi Bob! Edited",
      edited: true,
      updatedAt: past(800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).collection("messages").doc("msg_1").update({
      text: "",
      deleted: true,
      updatedAt: past(700),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(CONV_ID).collection("messages").doc("msg_1").update({
      text: "Revived",
      edited: true,
      updatedAt: past(600),
    })
  );
});

test("AppConfig allows only verified admin ntnaim34@gmail.com to write and blocks unverified spoof & non-HTTPS URLs", async () => {
  const ADMIN_UID = "admin_uid_001";
  const adminDb = dbFor(ADMIN_UID, { email: "ntnaim34@gmail.com", email_verified: true });
  const spoofDb = dbFor("spoof_uid", { email: "ntnaim34@gmail.com", email_verified: false });
  const aliceDb = dbFor(ALICE, { email: "alice@example.com", email_verified: true });
  const anonDb = dbFor(null);
  const ts = past(3000);

  const validConfig = {
    facebookUrl: "https://www.facebook.com/NAIM.ALWAYS.ON.FIRE",
    instagramUrl: "https://www.instagram.com/naim2007nn",
    tiktokUrl: "https://www.tiktok.com/@nobita_always_on_fire",
    youtubeUrl: "https://youtube.com/@nobitaincomezone",
    telegramUrl: "https://t.me/NAIM2007N",
    whatsappNumber: "+8801710498589",
    messengerUrl: "https://m.me/NAIM10N",
    apkDownloadUrl: "",
    announcement: "Welcome to Berry Chat!",
    updatedBy: ADMIN_UID,
    createdAt: ts,
    updatedAt: ts,
  };

  // Non-admin & unverified spoofed email & unauthenticated cannot write
  await assertFails(aliceDb.collection("appConfig").doc("public").set({ ...validConfig, updatedBy: ALICE }));
  await assertFails(spoofDb.collection("appConfig").doc("public").set({ ...validConfig, updatedBy: "spoof_uid" }));
  await assertFails(anonDb.collection("appConfig").doc("public").set(validConfig));

  // Invalid URL scheme rejected even for verified admin
  await assertFails(
    adminDb.collection("appConfig").doc("public").set({
      ...validConfig,
      facebookUrl: "javascript:alert(1)",
    })
  );

  // Verified admin creates and updates config
  await assertSucceeds(adminDb.collection("appConfig").doc("public").set(validConfig));
  await assertSucceeds(
    adminDb.collection("appConfig").doc("public").update({
      apkDownloadUrl: "https://example.com/berrychat.apk",
      updatedBy: ADMIN_UID,
      updatedAt: past(500),
    })
  );

  // Singleton public config is readable for Login/Settings, cannot be listed, deleted, or read under other IDs
  await assertSucceeds(aliceDb.collection("appConfig").doc("public").get());
  await assertSucceeds(anonDb.collection("appConfig").doc("public").get());
  await assertFails(anonDb.collection("appConfig").doc("other").get());
  await assertFails(aliceDb.collection("appConfig").get());
  await assertFails(aliceDb.collection("appConfig").doc("public").delete());

  // Verified admin can list all publicProfiles (limit <= 100), but still cannot read private user PII
  await assertSucceeds(adminDb.collection("publicProfiles").limit(100).get());
  await assertFails(spoofDb.collection("publicProfiles").limit(100).get());
  await assertFails(adminDb.collection("users").doc(ALICE).get());
});
