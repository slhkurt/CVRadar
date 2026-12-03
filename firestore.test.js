const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, now) {
  return {
    userId: uid,
    fullName: "Ayşe Yılmaz",
    email: "ayse@example.com",
    phone: "+90 555 123 4567",
    city: "İstanbul",
    headline: "Senior Android Developer",
    workPreference: "HYBRID",
    linkedinUrl: "https://www.linkedin.com/in/ayseyilmaz",
    portfolioUrl: "",
    githubUrl: "https://github.com/ayse",
    summaryNote: "Kotlin & Compose odaklı mobil geliştirici.",
    skills: ["Kotlin", "Jetpack Compose", "Coroutines"],
    asciiModeEnabled: false,
    freeAiMessagesUsed: 0,
    chatUnlockExpiresAtEpochMs: 0,
    adProgressCount: 0,
    createdAt: now,
    updatedAt: now,
  };
}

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any CVRadar collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, past)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("experiences").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("cvVersions").get());
});

test("Authenticated owner can create, update, and list own profile and subcollections", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      headline: "Staff Android Engineer",
      freeAiMessagesUsed: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("experiences").doc("exp_1").set({
      userId: ALICE_UID,
      roleTitle: "Android Engineer",
      company: "Tech A.Ş.",
      dateRange: "2022 - 2026",
      location: "İstanbul",
      responsibilities: "Jetpack Compose mimarisi ve performans iyileştirme.",
      tools: ["Kotlin", "Compose", "Firebase"],
      metrics: "%35 daha hızlı açılış süresi",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("experiences").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set({
      userId: ALICE_UID,
      name: "CVRadar",
      role: "Lead",
      dateRange: "2025",
      description: "ATS uyumlu CV oluşturucu",
      technologies: ["Kotlin", "Compose"],
      impact: "10K kullanıcı",
      linkUrl: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("educations").doc("edu_1").set({
      userId: ALICE_UID,
      institution: "İTÜ",
      degreeOrCertificate: "Bilgisayar Mühendisliği Lisans",
      fieldOfStudy: "Yazılım",
      dateRange: "2018 - 2022",
      itemType: "EDUCATION",
      details: "Onur derecesi",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cvVersions").doc("cv_1").set({
      userId: ALICE_UID,
      targetRole: "Android Developer",
      targetLevel: "Senior",
      languageCode: "tr",
      languageLabel: "Türkçe",
      focusMode: "BALANCED",
      atsScore: 88,
      keywordScore: 90,
      structureScore: 92,
      roleClarityScore: 85,
      completenessScore: 84,
      cvText: "ÖZET\nDeneyimli Android geliştirici...",
      coverMessage: "Merhaba, pozisyon için başvuruyorum.",
      matchedKeywords: ["Kotlin", "Compose"],
      missingKeywords: ["GraphQL"],
      improvementTips: ["Ölçülebilir metrik ekleyin."],
      interviewTipsJson: "[]",
      jobPostingSnippet: "Senior Android Developer aranıyor",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("careerNotes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Hedef Şirketler",
      content: "Fintech ve ürün odaklı ekiplere odaklan.",
      category: "GOAL",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("chatMessages").doc("msg_1").set({
      userId: ALICE_UID,
      sender: "USER",
      text: "Hangi sertifikayı almalıyım?",
      createdAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("recommendedJobs").doc("job_1").set({
      userId: ALICE_UID,
      title: "Senior Android Engineer",
      companyOrSource: "LinkedIn İş Arama",
      workMode: "Hibrit",
      location: "İstanbul",
      matchScore: 91,
      matchReason: "Kotlin ve Compose deneyiminizle güçlü uyum.",
      missingKeywordHint: "CI/CD vurgusu ekleyin",
      applyOrSearchUrl: "https://www.linkedin.com/jobs/search/?keywords=Android",
      createdAt: created,
    })
  );
});

test("Cross-user access and invalid/shadow payloads are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  // Bob cannot read or update Alice's profile or experiences
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ headline: "Hacked", updatedAt: new Date(Date.now() - 500) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("experiences").get());

  // Reject ghost field (`id` or `isAdmin`)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("experiences").doc("exp_bad").set({
      id: "exp_bad",
      userId: ALICE_UID,
      roleTitle: "Android",
      company: "Co",
      dateRange: "2024",
      location: "",
      responsibilities: "",
      tools: [],
      metrics: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("careerNotes").doc("note_future").set({
      userId: ALICE_UID,
      title: "Future",
      content: "Bad",
      category: "GENERAL",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
