const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_majed_001";
const ADMIN_EMAIL = "majedbhuya@gmail.com";
const ALICE_UID = "alice_nkl_123";
const BOB_UID = "bob_nkl_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validProfile(uid, email = "player@gmail.com", now = new Date(Date.now() - 2000)) {
  return {
    userId: uid,
    email,
    displayName: "Noakhali Driver",
    takaBalance: 500,
    unlockedOutfits: ["default_lungi"],
    equippedOutfit: "default_lungi",
    unlockedStickers: ["mayer_doa"],
    equippedSticker: "mayer_doa",
    isBanned: false,
    createdAt: now,
    updatedAt: now,
  };
}

function adminContext() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  });
}

test("GlobalConfig is readable by anyone/guest, writable ONLY by verified majedbhuya@gmail.com", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const spoofUnverifiedAdmin = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const superAdminDb = adminContext().firestore();

  // Guest/public read of globalConfig succeeds
  await assertSucceeds(unauthDb.collection("settings").doc("globalConfig").get());
  await assertSucceeds(aliceDb.collection("settings").doc("globalConfig").get());

  const validConfig = {
    billboards: [{ id: "bb_1", captionBn: "বিজ্ঞাপন", imageUrl: "", base64Image: "" }],
    outfitPrices: { red_panjabi: 600 },
    stickerPrices: { noakhali_express: 400 },
    customStickers: [{ id: "cst_123", titleBn: "নোয়াখালী সেরা", priceTaka: 700, bgHex: "#006A4E", textHex: "#FFEB66", borderHex: "#F4B400" }],
    speedMultiplier: 1.2,
    trafficDensity: 1.1,
    gasBurnRate: 0.9,
    takaMultiplier: 2,
    obstacleFrequency: 1.0,
    weatherMode: "RAINY",
    landmarkMaijdee: "মাইজদী কোর্ট - জিরো পয়েন্ট",
    landmarkSonapur: "সোনাপুর বাস স্ট্যান্ড",
    landmarkNoakhali: "নোয়াখালী বিভাগ চাই",
    noticeText: "আজকে ২x টাকা বোনাস!",
    maintenanceMode: false,
    maintenanceMessage: "আপডেট চলছে",
    updatedAt: new Date(Date.now() - 1000),
  };

  // Non-admin & unverified spoofed admin MUST be denied
  await assertFails(unauthDb.collection("settings").doc("globalConfig").set(validConfig));
  await assertFails(aliceDb.collection("settings").doc("globalConfig").set(validConfig));
  await assertFails(spoofUnverifiedAdmin.collection("settings").doc("globalConfig").set(validConfig));

  // Verified majedbhuya@gmail.com succeeds
  await assertSucceeds(superAdminDb.collection("settings").doc("globalConfig").set(validConfig));

  // Listing settings collection is denied even for admin
  await assertFails(aliceDb.collection("settings").get());
});

test("Super Admin can list users, adjust Taka, unlock custom stickers, and ban accounts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const superAdminDb = adminContext().firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, "alice@gmail.com", created)));

  // Regular user cannot list all users or ban themselves
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({ isBanned: true, updatedAt: new Date(Date.now() - 500) }));

  // Owner can equip admin-created custom sticker slug once unlocked
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      unlockedStickers: ["mayer_doa", "cst_123"],
      equippedSticker: "cst_123",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Admin can list users and add Taka + ban Alice
  await assertSucceeds(superAdminDb.collection("users").get());
  await assertSucceeds(
    superAdminDb.collection("users").doc(ALICE_UID).update({
      takaBalance: 5000,
      isBanned: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Banned user can no longer modify their own profile
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      takaBalance: 99999,
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Cross-user access and unauthenticated user writes remain strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(validProfile(BOB_UID, "bob@gmail.com"));
  });
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();

  await assertFails(unauthDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).update({ takaBalance: 1 }));
});
