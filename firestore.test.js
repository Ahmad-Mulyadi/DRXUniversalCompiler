const test = require('node:test');
const assert = require('node:assert');
const { initializeTestEnvironment, assertFails, assertSucceeds } = require('@firebase/rules-unit-testing');
const fs = require('node:fs');
const { serverTimestamp, doc, setDoc, getDoc, getDocs, collection, updateDoc, deleteDoc } = require('firebase/firestore');

const PROJECT_ID = 'derrexblog-471614';
const DATABASE_ID = 'ai-studio-android-drxunive-b8424a65-2335-4c95-9a33-2b0626d4147c';

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DATABASE_ID,
      rules: fs.readFileSync('firestore.rules', 'utf8'),
      host: '127.0.0.1',
      port: 8085
    }
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test('DRX Firestore Security Rules & Kotlin Parity', async (t) => {
  await testEnv.clearFirestore();

  const aliceCtx = testEnv.authenticatedContext('alice_uid', { email: 'alice@example.com' });
  const bobCtx = testEnv.authenticatedContext('bob_uid', { email: 'bob@example.com' });
  const unauthCtx = testEnv.unauthenticatedContext();

  const aliceDb = aliceCtx.firestore(DATABASE_ID);
  const bobDb = bobCtx.firestore(DATABASE_ID);
  const unauthDb = unauthCtx.firestore(DATABASE_ID);

  await t.test('Unauthenticated read/write is strictly denied', async () => {
    await assertFails(getDocs(collection(unauthDb, 'users/alice_uid/projects')));
    await assertFails(setDoc(doc(unauthDb, 'users/alice_uid/projects/p1'), { name: 'Hack' }));
  });

  await t.test('Owner can create, list, update, and delete UserProject matching Kotlin schema', async () => {
    const projectPayload = {
      userId: 'alice_uid',
      name: 'NeonPulseApp',
      type: 'ANDROID_KOTLIN',
      version: '1.0.0',
      versionCode: 1,
      packageName: 'com.derrex.neonpulse',
      relativeFolder: 'Projects/Android/NeonPulseApp',
      description: 'Jetpack Compose Android application project',
      gitBranch: 'main',
      compiler: 'gradle',
      architecture: 'ARM64_V8A',
      buildType: 'DEBUG',
      outputFormat: 'APK',
      lastBuildStatus: 'IDLE',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };

    const ref = doc(aliceDb, 'users/alice_uid/projects/proj_1');
    await assertSucceeds(setDoc(ref, projectPayload));
    await assertSucceeds(getDoc(ref));
    await assertSucceeds(getDocs(collection(aliceDb, 'users/alice_uid/projects')));

    // Valid partial update
    await assertSucceeds(updateDoc(ref, {
      lastBuildStatus: 'SUCCESS',
      updatedAt: serverTimestamp()
    }));

    // Cross-user read/write denied
    await assertFails(getDoc(doc(bobDb, 'users/alice_uid/projects/proj_1')));
    await assertFails(getDocs(collection(bobDb, 'users/alice_uid/projects')));
    await assertFails(updateDoc(doc(bobDb, 'users/alice_uid/projects/proj_1'), { name: 'Stolen' }));
    await assertFails(deleteDoc(doc(bobDb, 'users/alice_uid/projects/proj_1')));

    // Ghost field injection denied
    await assertFails(setDoc(doc(aliceDb, 'users/alice_uid/projects/proj_ghost'), {
      ...projectPayload,
      id: 'proj_ghost'
    }));

    // Immutable createdAt mutation denied
    await assertFails(updateDoc(ref, {
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    }));
  });

  await t.test('Owner can create, update, and read BuildJobRecord including exit=127 diagnostics', async () => {
    const buildPayload = {
      userId: 'alice_uid',
      projectId: 'proj_1',
      projectName: 'NeonPulseApp',
      version: '1.0.0',
      compilerVersion: 'gradle',
      architecture: 'arm64-v8a',
      outputFormat: 'apk',
      outputFileName: 'DRX_NeonPulseApp_1.0.0_DEBUG.apk',
      outputPath: '',
      artifactUrl: '',
      status: 'QUEUED',
      stageNumber: 1,
      durationMs: 0,
      exitCode: -1,
      missingBinary: '',
      errorSummary: '',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };

    const buildRef = doc(aliceDb, 'users/alice_uid/builds/job_1');
    await assertSucceeds(setDoc(buildRef, buildPayload));
    await assertSucceeds(updateDoc(buildRef, {
      status: 'FAILED',
      stageNumber: 6,
      durationMs: 248,
      exitCode: 127,
      missingBinary: 'gradle',
      errorSummary: 'sh: 1: gradle: not found (exit 127)',
      updatedAt: serverTimestamp()
    }));

    // Cannot change projectId on update
    await assertFails(updateDoc(buildRef, {
      projectId: 'proj_other',
      updatedAt: serverTimestamp()
    }));

    // Cross-user build access denied
    await assertFails(getDocs(collection(bobDb, 'users/alice_uid/builds')));
  });

  await t.test('Owner can save and read UserCloudPrefs at settings doc only', async () => {
    const prefsPayload = {
      userId: 'alice_uid',
      themeMode: 'DRX_DARK',
      customAccentHex: 0xFF8B5CF6,
      backendUrl: 'https://drx-compiler.a.run.app',
      editorFontSizeSp: 13,
      wordWrap: false,
      showMinimap: true,
      gitAuthorName: 'DerreX',
      highThinking: false,
      updatedAt: serverTimestamp()
    };

    await assertSucceeds(setDoc(doc(aliceDb, 'users/alice_uid/preferences/settings'), prefsPayload));
    await assertFails(setDoc(doc(aliceDb, 'users/alice_uid/preferences/other_doc'), prefsPayload));
    await assertFails(getDoc(doc(bobDb, 'users/alice_uid/preferences/settings')));
  });
});
