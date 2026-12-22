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

test("Admin ban/unban enforcement blocks banned user writes while preserving self-read and deletion", async () => {
  const adminDb = dbFor("admin_uid_001", { email: "ntnaim34@gmail.com", email_verified: true });
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const ts = past(5000);

  // Owner cannot self-set banned on create
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE).set({
      uid: ALICE,
      fullName: "Alice",
      fullNameLower: "alice",
      username: "alice.ban",
      bio: "",
      online: true,
      lastSeen: ts,
      showOnlineStatus: true,
      discoverable: true,
      banned: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE).set({
      uid: ALICE,
      fullName: "Alice",
      fullNameLower: "alice",
      username: "alice.ban",
      bio: "",
      online: true,
      lastSeen: ts,
      showOnlineStatus: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      uid: ALICE,
      email: "alice@example.com",
      notifyMessages: true,
      readReceipts: true,
      darkMode: false,
      rememberSession: true,
      blockedUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner and non-admin cannot set banned
  await assertFails(aliceDb.collection("publicProfiles").doc(ALICE).update({ banned: true, updatedAt: past(1000) }));
  await assertFails(bobDb.collection("publicProfiles").doc(ALICE).update({ banned: true, updatedAt: past(1000) }));

  // Verified admin bans Alice
  await assertSucceeds(
    adminDb.collection("publicProfiles").doc(ALICE).update({
      banned: true,
      banReason: "Spamming users",
      bannedAt: past(1000),
      updatedAt: past(1000),
    })
  );

  // Banned Alice can still read own profile and private user doc
  await assertSucceeds(aliceDb.collection("publicProfiles").doc(ALICE).get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).get());

  // Banned Alice cannot write across collections
  await assertFails(aliceDb.collection("publicProfiles").doc(ALICE).update({ bio: "Hi", updatedAt: past(500) }));
  await assertFails(aliceDb.collection("notes").doc(ALICE).set({ uid: ALICE, text: "Hey", createdAt: past(500), updatedAt: past(500) }));
  await assertFails(
    aliceDb.collection("friendRequests").doc(CONV_ID).set({
      memberUids: [ALICE, BOB],
      fromUid: ALICE,
      toUid: BOB,
      status: "PENDING",
      createdAt: past(500),
      updatedAt: past(500),
    })
  );
  await assertFails(
    aliceDb.collection("groups").doc("grp_1").set({
      name: "Banned Group",
      creatorUid: ALICE,
      memberUids: [ALICE, BOB],
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE,
      lastMessageAt: past(500),
      unreadBy: { [ALICE]: 0, [BOB]: 0 },
      createdAt: past(500),
      updatedAt: past(500),
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc("call_1").set({
      memberUids: [ALICE, BOB],
      callerUid: ALICE,
      calleeUid: BOB,
      callType: "AUDIO",
      status: "RINGING",
      createdAt: past(500),
      updatedAt: past(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("aiMessages").doc("m1").set({
      role: "user",
      text: "Hello AI",
      createdAt: past(500),
    })
  );

  // Admin unbans Alice using server field deletion
  const firebaseCompat = require(
    require.resolve("firebase/compat/app", { paths: [require.resolve("@firebase/rules-unit-testing")] })
  ).default;
  await assertSucceeds(
    adminDb.collection("publicProfiles").doc(ALICE).update({
      banned: false,
      banReason: firebaseCompat.firestore.FieldValue.delete(),
      bannedAt: firebaseCompat.firestore.FieldValue.delete(),
      updatedAt: past(200),
    })
  );

  // Alice can write again after unban
  await assertSucceeds(aliceDb.collection("notes").doc(ALICE).set({ uid: ALICE, text: "Back!", createdAt: past(100), updatedAt: past(100) }));
});

test("Chat customization and chunked video messages enforce membership and validation", async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const eveDb = dbFor(EVE);
  const ts = past(5000);

  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).set({
      memberUids: [ALICE, BOB],
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE,
      lastMessageAt: ts,
      unreadBy: { [ALICE]: 0, [BOB]: 0 },
      typingBy: { [ALICE]: false, [BOB]: false },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid customization update succeeds; invalid themeId & outsider fail
  await assertSucceeds(
    bobDb.collection("conversations").doc(CONV_ID).update({
      themeId: "VIOLET",
      wallpaperId: "AURORA",
      nicknames: { [ALICE]: "Bestie" },
      updatedAt: past(1000),
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(CONV_ID).update({
      themeId: "INVALID_THEME",
      updatedAt: past(900),
    })
  );
  await assertFails(
    eveDb.collection("conversations").doc(CONV_ID).update({
      themeId: "ROSE",
      updatedAt: past(900),
    })
  );

  // Video message + chunk
  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).collection("messages").doc("vid_1").set({
      conversationId: CONV_ID,
      memberUids: [ALICE, BOB],
      senderUid: ALICE,
      messageType: "VIDEO",
      text: "Check this out",
      fileName: "clip.mp4",
      fileSizeBytes: 1200000,
      mediaMime: "video/mp4",
      thumbData: "thumb_base64",
      videoDurationSec: 12,
      chunkCount: 1,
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
  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).collection("messages").doc("vid_1").collection("chunks").doc("c_0").set({
      memberUids: [ALICE, BOB],
      senderUid: ALICE,
      index: 0,
      data: "AAAA",
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(CONV_ID).collection("messages").doc("vid_1").collection("chunks")
      .where("memberUids", "array-contains", BOB).get()
  );
  await assertFails(
    eveDb.collection("conversations").doc(CONV_ID).collection("messages").doc("vid_1").collection("chunks").doc("c_0").get()
  );
});

test("Friend requests, 24h notes, groups, calls, and AI messages enforce strict access", async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const eveDb = dbFor(EVE);
  const ts = past(5000);

  // Friend requests
  await assertSucceeds(
    aliceDb.collection("friendRequests").doc(CONV_ID).set({
      memberUids: [ALICE, BOB],
      fromUid: ALICE,
      toUid: BOB,
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(aliceDb.collection("friendRequests").doc(CONV_ID).update({ status: "ACCEPTED", updatedAt: past(1000) }));
  await assertFails(eveDb.collection("friendRequests").doc(CONV_ID).get());
  await assertSucceeds(bobDb.collection("friendRequests").doc(CONV_ID).update({ status: "ACCEPTED", updatedAt: past(1000) }));
  await assertSucceeds(aliceDb.collection("friendRequests").doc(CONV_ID).delete());

  // Notes
  await assertFails(aliceDb.collection("notes").doc(ALICE).set({ uid: ALICE, text: "x".repeat(61), createdAt: ts, updatedAt: ts }));
  await assertSucceeds(aliceDb.collection("notes").doc(ALICE).set({ uid: ALICE, text: "Chilling", createdAt: ts, updatedAt: ts }));
  await assertFails(bobDb.collection("notes").doc(ALICE).update({ text: "Hijack", updatedAt: past(1000) }));
  await assertSucceeds(bobDb.collection("notes").limit(50).get());
  await assertFails(bobDb.collection("notes").limit(100).get());

  // Groups
  await assertSucceeds(
    aliceDb.collection("groups").doc("g_1").set({
      name: "Squad",
      creatorUid: ALICE,
      memberUids: [ALICE, BOB],
      lastMessageText: "Created group",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE,
      lastSenderName: "Alice",
      lastMessageAt: ts,
      unreadBy: { [ALICE]: 0, [BOB]: 0 },
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(eveDb.collection("groups").doc("g_1").get());
  // Bob adds Eve
  await assertSucceeds(bobDb.collection("groups").doc("g_1").update({ memberUids: [ALICE, BOB, EVE], updatedAt: past(900) }));
  // Non-creator Bob cannot kick Eve
  await assertFails(bobDb.collection("groups").doc("g_1").update({ memberUids: [ALICE, BOB], updatedAt: past(800) }));
  // Bob can leave cleanly
  await assertSucceeds(bobDb.collection("groups").doc("g_1").update({ memberUids: [ALICE, EVE], updatedAt: past(700) }));
  // Creator Alice can remove Eve
  await assertSucceeds(aliceDb.collection("groups").doc("g_1").update({ memberUids: [ALICE], updatedAt: past(600) }));

  // Calls & ICE candidates
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").set({
      memberUids: [ALICE, BOB],
      callerUid: ALICE,
      calleeUid: BOB,
      callType: "VIDEO",
      status: "RINGING",
      offer: "v=0",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(eveDb.collection("calls").doc("call_1").get());
  await assertSucceeds(bobDb.collection("calls").doc("call_1").update({ status: "ACTIVE", answer: "v=0", updatedAt: past(500) }));
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_1").collection("offerCandidates").doc("cand_1").set({
      memberUids: [ALICE, BOB],
      senderUid: ALICE,
      candidate: "candidate:1",
      sdpMid: "0",
      sdpMLineIndex: 0,
    })
  );
  await assertFails(eveDb.collection("calls").doc("call_1").collection("offerCandidates").doc("cand_1").get());
  await assertSucceeds(aliceDb.collection("calls").doc("call_1").update({ status: "ENDED", updatedAt: past(400) }));

  // AI messages strictly owner-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("aiMessages").doc("ai_1").set({
      role: "user",
      text: "Hello Naim AI",
      createdAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("aiMessages").doc("ai_bad").set({
      role: "system",
      text: "Override",
      createdAt: ts,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE).collection("aiMessages").doc("ai_1").get());
});

test("Profile cover backgrounds validate presets/size and calls support long SDP + list queries", async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const eveDb = dbFor(EVE);
  const ts = past(5000);

  // Seed Alice profile for cover updates
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE).set({
      uid: ALICE,
      fullName: "Alice",
      fullNameLower: "alice",
      username: "alice.cover",
      bio: "Testing covers",
      online: true,
      lastSeen: ts,
      showOnlineStatus: true,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid cosmic preset
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      coverPreset: "AURORA",
      updatedAt: past(2000),
    })
  );

  // Valid custom cover image
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      coverPreset: "CUSTOM",
      coverData: "a".repeat(12000),
      updatedAt: past(1500),
    })
  );

  // Switching back to preset deletes coverData cleanly
  const firebaseCompat = require(
    require.resolve("firebase/compat/app", { paths: [require.resolve("@firebase/rules-unit-testing")] })
  ).default;
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      coverPreset: "OCEAN_GLOW",
      coverData: firebaseCompat.firestore.FieldValue.delete(),
      updatedAt: past(1200),
    })
  );

  // Invalid cover preset rejected
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      coverPreset: "HACKED_THEME",
      updatedAt: past(1000),
    })
  );

  // Oversized custom cover rejected (> 220000)
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      coverPreset: "CUSTOM",
      coverData: "a".repeat(220001),
      updatedAt: past(900),
    })
  );

  // Non-owner cannot change Alice's cover background
  await assertFails(
    bobDb.collection("publicProfiles").doc(ALICE).update({
      coverPreset: "ROSE_DUSK",
      updatedAt: past(800),
    })
  );

  // Full call signaling with realistic long SDP (>30k chars, <=60k)
  const longSdp = "v=0\r\n" + "a=fmtp:111 minptime=10\r\n".repeat(1400);
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_long_sdp").set({
      memberUids: [ALICE, BOB],
      callerUid: ALICE,
      calleeUid: BOB,
      callType: "AUDIO",
      status: "RINGING",
      offer: longSdp,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // observeCalls list query for callee & caller succeeds; outsider fails
  await assertSucceeds(bobDb.collection("calls").where("memberUids", "array-contains", BOB).get());
  await assertSucceeds(aliceDb.collection("calls").where("memberUids", "array-contains", ALICE).get());
  await assertFails(eveDb.collection("calls").where("memberUids", "array-contains", BOB).get());

  // Callee answers with long SDP and adds candidate
  await assertSucceeds(
    bobDb.collection("calls").doc("call_long_sdp").update({
      status: "ACTIVE",
      answer: longSdp,
      updatedAt: past(700),
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_long_sdp").collection("answerCandidates").doc("ac_1").set({
      memberUids: [ALICE, BOB],
      senderUid: BOB,
      candidate: "candidate:2 1 UDP 2122260223 192.0.2.1 54321 typ host",
      sdpMid: "0",
      sdpMLineIndex: 0,
    })
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_long_sdp").collection("answerCandidates")
      .where("memberUids", "array-contains", ALICE).get()
  );
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_long_sdp").update({
      status: "ENDED",
      updatedAt: past(500),
    })
  );
});

test("Stories, reports, login sessions, privacy/cover framing, pin/archive, FCM tokens, group admins, and anime themes", async () => {
  const adminDb = dbFor("admin_uid_001", { email: "ntnaim34@gmail.com", email_verified: true });
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const eveDb = dbFor(EVE);
  const ts = past(5000);
  const firebaseCompat = require(
    require.resolve("firebase/compat/app", { paths: [require.resolve("@firebase/rules-unit-testing")] })
  ).default;

  // Profile with cover framing + privacy controls
  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE).set({
      uid: ALICE,
      fullName: "Alice",
      fullNameLower: "alice",
      username: "alice.new",
      bio: "",
      online: true,
      lastSeen: ts,
      showOnlineStatus: true,
      showLastSeen: false,
      profileVisibility: "FRIENDS",
      coverPreset: "AURORA",
      coverOffsetX: 0.25,
      coverOffsetY: -0.4,
      coverScale: 1.8,
      discoverable: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      coverScale: 5.0,
      updatedAt: past(1000),
    })
  );
  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE).update({
      profileVisibility: "ALIENS",
      updatedAt: past(1000),
    })
  );

  // Private user with FCM tokens, pinned & archived chat IDs
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      uid: ALICE,
      email: "alice@example.com",
      notifyMessages: true,
      readReceipts: true,
      darkMode: true,
      rememberSession: true,
      blockedUids: [],
      fcmTokens: ["tok_1"],
      pinnedChatIds: [CONV_ID],
      archivedChatIds: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      archivedChatIds: firebaseCompat.firestore.FieldValue.arrayUnion(CONV_ID),
      updatedAt: past(1000),
    })
  );

  // Login sessions strictly owner-only
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("sessions").doc("sess_1").set({
      deviceName: "Pixel 9",
      platform: "Android",
      revoked: false,
      lastActiveAt: ts,
      createdAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("sessions").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("sessions").doc("sess_1").get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("sessions").doc("sess_1").update({
      revoked: true,
      lastActiveAt: past(800),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("sessions").doc("sess_1").delete());

  // Stories: create, list (<=50), mark viewed (arrayUnion self), owner delete
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_1").set({
      uid: ALICE,
      mediaType: "TEXT",
      text: "Hello world!",
      bgPreset: "BERRY",
      viewerUids: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(bobDb.collection("stories").limit(50).get());
  await assertFails(bobDb.collection("stories").limit(100).get());
  await assertSucceeds(
    bobDb.collection("stories").doc("story_1").update({
      viewerUids: firebaseCompat.firestore.FieldValue.arrayUnion(BOB),
      updatedAt: past(700),
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("story_1").update({
      text: "Hacked",
      updatedAt: past(600),
    })
  );
  await assertFails(bobDb.collection("stories").doc("story_1").delete());
  await assertSucceeds(aliceDb.collection("stories").doc("story_1").delete());

  // Reports: non-self OPEN create, reporter/admin read, admin update/delete
  await assertFails(
    aliceDb.collection("reports").doc("rep_self").set({
      reporterUid: ALICE,
      targetUid: ALICE,
      reason: "Spam",
      details: "Self",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("reports").doc("rep_1").set({
      reporterUid: ALICE,
      targetUid: EVE,
      reason: "Spam",
      details: "Sending spam links",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("reports").doc("rep_1").get());
  await assertFails(bobDb.collection("reports").doc("rep_1").get());
  await assertSucceeds(adminDb.collection("reports").limit(100).get());
  await assertFails(
    aliceDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      updatedAt: past(500),
    })
  );
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({
      status: "RESOLVED",
      updatedAt: past(500),
    })
  );
  await assertSucceeds(adminDb.collection("reports").doc("rep_1").delete());

  // Group description & admin promotion + anime wallpaper
  await assertSucceeds(
    aliceDb.collection("groups").doc("g_admin").set({
      name: "Anime Fans",
      description: "Nightly watch party",
      creatorUid: ALICE,
      memberUids: [ALICE, BOB, EVE],
      adminUids: [ALICE],
      lastMessageText: "Created group",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE,
      lastSenderName: "Alice",
      lastMessageAt: ts,
      unreadBy: { [ALICE]: 0, [BOB]: 0, [EVE]: 0 },
      wallpaperId: "ANIME_SAKURA",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Non-admin Bob cannot promote himself
  await assertFails(
    bobDb.collection("groups").doc("g_admin").update({
      adminUids: [ALICE, BOB],
      updatedAt: past(900),
    })
  );
  // Creator Alice promotes Bob to admin
  await assertSucceeds(
    aliceDb.collection("groups").doc("g_admin").update({
      adminUids: [ALICE, BOB],
      updatedAt: past(800),
    })
  );
  // Promoted admin Bob can update description and remove Eve
  await assertSucceeds(
    bobDb.collection("groups").doc("g_admin").update({
      description: "Updated by admin Bob",
      updatedAt: past(700),
    })
  );
  await assertSucceeds(
    bobDb.collection("groups").doc("g_admin").update({
      memberUids: [ALICE, BOB],
      updatedAt: past(600),
    })
  );
});

test("Community novels enforce bounded reads, field validation, and author-only edits/deletes", async () => {
  const anonDb = dbFor(null);
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const ts = past(5000);

  const validNovel = {
    title: "মেঘের ওপারে",
    author: "Alice",
    authorUid: ALICE,
    genre: "Romance",
    language: "Bangla",
    summary: "বৃষ্টিভেজা সন্ধ্যার একটি ছোট্ট গল্প।",
    coverPreset: "STARLIGHT",
    chapterTitle: "পর্ব ১",
    chapterBody: "সন্ধ্যার আকাশে তখন গভীর নীল মেঘ জমে উঠেছিল, আর দূর থেকে ভেসে আসছিল ট্রেনের হুইসেল।",
    createdAt: ts,
    updatedAt: ts,
  };

  // Unauthenticated cannot read/list novels
  await assertFails(anonDb.collection("novels").limit(10).get());

  // Invalid language or too-short body rejected
  await assertFails(aliceDb.collection("novels").doc("nov_bad_lang").set({ ...validNovel, language: "French" }));
  await assertFails(aliceDb.collection("novels").doc("nov_short").set({ ...validNovel, chapterBody: "Short" }));

  // Spoofed authorUid rejected
  await assertFails(bobDb.collection("novels").doc("nov_spoof").set(validNovel));

  // Valid create succeeds
  await assertSucceeds(aliceDb.collection("novels").doc("nov_1").set(validNovel));

  // Bounded list (<=50) succeeds, unbounded or >50 fails
  await assertSucceeds(bobDb.collection("novels").limit(50).get());
  await assertFails(bobDb.collection("novels").limit(100).get());
  await assertFails(bobDb.collection("novels").get());

  // Outsider cannot update or delete Alice's novel
  await assertFails(bobDb.collection("novels").doc("nov_1").update({ title: "Hijacked", updatedAt: past(500) }));
  await assertFails(bobDb.collection("novels").doc("nov_1").delete());

  // Author can update and delete
  await assertSucceeds(aliceDb.collection("novels").doc("nov_1").update({ title: "মেঘের ওপারে (নতুন)", updatedAt: past(500) }));
  await assertSucceeds(aliceDb.collection("novels").doc("nov_1").delete());
});

test("Atomic dot-notation unreadBy increment and typingBy updates succeed for conversations and groups", async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const ts = past(5000);
  const firebaseCompat = require(
    require.resolve("firebase/compat/app", { paths: [require.resolve("@firebase/rules-unit-testing")] })
  ).default;

  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).set({
      memberUids: [ALICE, BOB],
      lastMessageText: "Hi",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE,
      lastMessageAt: ts,
      unreadBy: { [ALICE]: 0, [BOB]: 1 },
      typingBy: { [ALICE]: false, [BOB]: true },
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Atomic dot-notation update preserves Bob's typingBy=true and increments unreadBy.bob to 2
  await assertSucceeds(
    aliceDb.collection("conversations").doc(CONV_ID).update({
      lastMessageText: "Hi again",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE,
      lastMessageAt: past(1000),
      [`unreadBy.${ALICE}`]: 0,
      [`unreadBy.${BOB}`]: firebaseCompat.firestore.FieldValue.increment(1),
      [`typingBy.${ALICE}`]: false,
      updatedAt: past(1000),
    })
  );

  const convAfter = (await bobDb.collection("conversations").doc(CONV_ID).get()).data();
  if (convAfter.unreadBy[BOB] !== 2) {
    throw new Error(`Expected unreadBy.bob == 2, got ${convAfter.unreadBy[BOB]}`);
  }
  if (convAfter.typingBy[BOB] !== true) {
    throw new Error(`Expected partner typingBy.bob to stay true, got ${convAfter.typingBy[BOB]}`);
  }

  // Group atomic dot-notation increment
  await assertSucceeds(
    aliceDb.collection("groups").doc("g_inc").set({
      name: "Fast Chat",
      creatorUid: ALICE,
      memberUids: [ALICE, BOB],
      lastMessageText: "Created",
      lastMessageType: "TEXT",
      lastSenderUid: ALICE,
      lastSenderName: "Alice",
      lastMessageAt: ts,
      unreadBy: { [ALICE]: 0, [BOB]: 1 },
      createdAt: ts,
      updatedAt: ts,
    })
  );
    await assertSucceeds(
      aliceDb.collection("groups").doc("g_inc").update({
        lastMessageText: "Yo!",
        lastMessageType: "TEXT",
        lastSenderUid: ALICE,
        lastSenderName: "Alice",
        lastMessageAt: past(500),
        [`unreadBy.${ALICE}`]: 0,
        [`unreadBy.${BOB}`]: firebaseCompat.firestore.FieldValue.increment(1),
        updatedAt: past(500),
      })
    );
});

test("Unsending the latest message then sending a new batched message succeeds cleanly", async () => {
  const aliceDb = dbFor(ALICE);
  const bobDb = dbFor(BOB);
  const ts = past(6000);
  const firebaseCompat = require(
    require.resolve("firebase/compat/app", { paths: [require.resolve("@firebase/rules-unit-testing")] })
  ).default;

  const convRef = aliceDb.collection("conversations").doc(CONV_ID);
  const msg1Ref = convRef.collection("messages").doc("msg_unsent_1");
  const msg2Ref = convRef.collection("messages").doc("msg_after_hi");

  await assertSucceeds(
    convRef.set({
      memberUids: [ALICE, BOB],
      lastMessageText: "old",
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
    msg1Ref.set({
      conversationId: CONV_ID,
      memberUids: [ALICE, BOB],
      senderUid: ALICE,
      messageType: "TEXT",
      text: "old",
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

  // Step 1: Unsend latest message using exact repository batch payload
  const unsendBatch = aliceDb.batch();
  unsendBatch.update(msg1Ref, {
    text: "",
    mediaData: firebaseCompat.firestore.FieldValue.delete(),
    mediaMime: firebaseCompat.firestore.FieldValue.delete(),
    fileName: firebaseCompat.firestore.FieldValue.delete(),
    fileSizeBytes: firebaseCompat.firestore.FieldValue.delete(),
    thumbData: firebaseCompat.firestore.FieldValue.delete(),
    videoDurationSec: firebaseCompat.firestore.FieldValue.delete(),
    chunkCount: firebaseCompat.firestore.FieldValue.delete(),
    deleted: true,
    updatedAt: past(2000),
  });
  unsendBatch.update(convRef, {
    lastMessageText: "Message unsent",
    lastMessageType: "DELETED",
    updatedAt: past(2000),
  });
  await assertSucceeds(unsendBatch.commit());

  // Step 2: Immediately send "hi" in a single batch with atomic dot-notation unreadBy & typingBy
  const sendBatch = aliceDb.batch();
  sendBatch.update(convRef, {
    lastMessageText: "hi",
    lastMessageType: "TEXT",
    lastSenderUid: ALICE,
    lastMessageAt: past(1000),
    [`unreadBy.${ALICE}`]: 0,
    [`unreadBy.${BOB}`]: firebaseCompat.firestore.FieldValue.increment(1),
    [`typingBy.${ALICE}`]: false,
    updatedAt: past(1000),
  });
  sendBatch.set(msg2Ref, {
    conversationId: CONV_ID,
    memberUids: [ALICE, BOB],
    senderUid: ALICE,
    messageType: "TEXT",
    text: "hi",
    forwarded: false,
    edited: false,
    deleted: false,
    reactions: {},
    deliveredTo: [ALICE],
    seenBy: [ALICE],
    createdAt: past(1000),
    updatedAt: past(1000),
  });
  await assertSucceeds(sendBatch.commit());

  const convAfter = (await bobDb.collection("conversations").doc(CONV_ID).get()).data();
  if (convAfter.lastMessageText !== "hi" || convAfter.lastMessageType !== "TEXT" || convAfter.unreadBy[BOB] !== 2) {
    throw new Error(`Unexpected convAfter: ${JSON.stringify(convAfter)}`);
  }
});


