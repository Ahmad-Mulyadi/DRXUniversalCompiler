import { initializeApp, getApps } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, FieldValue } from 'firebase-admin/firestore';
import { env } from '../config/env';

const app =
  getApps().length > 0
    ? getApps()[0]
    : initializeApp({
        projectId: env.GCP_PROJECT_ID,
      });

export const firebaseAuth = getAuth(app);
export const firestoreDb = getFirestore(app, env.FIRESTORE_DATABASE_ID);

export interface CloudBuildJobDoc {
  userId: string;
  projectId: string;
  projectName: string;
  version: string;
  compilerVersion: string;
  architecture: string;
  outputFormat: string;
  outputFileName: string;
  outputPath: string;
  artifactUrl: string;
  status: string;
  stageNumber: number;
  durationMs: number;
  exitCode: number;
  missingBinary: string;
  errorSummary: string;
  cloudBuildId?: string;
  gcsSourceUri?: string;
  createdAt: FirebaseFirestore.FieldValue;
  updatedAt: FirebaseFirestore.FieldValue;
}

export async function saveBuildJobRecord(
  uid: string,
  jobId: string,
  data: Partial<CloudBuildJobDoc>,
  isCreate: boolean
): Promise<void> {
  const ref = firestoreDb.collection('users').doc(uid).collection('builds').doc(jobId);
  if (isCreate) {
    await ref.set({
      userId: uid,
      projectId: data.projectId ?? '',
      projectName: data.projectName ?? 'DRXProject',
      version: data.version ?? '1.0.0',
      compilerVersion: data.compilerVersion ?? 'Auto-Detect',
      architecture: data.architecture ?? 'arm64-v8a',
      outputFormat: data.outputFormat ?? 'apk',
      outputFileName: data.outputFileName ?? '',
      outputPath: data.outputPath ?? '',
      artifactUrl: data.artifactUrl ?? '',
      status: data.status ?? 'QUEUED',
      stageNumber: data.stageNumber ?? 1,
      durationMs: data.durationMs ?? 0,
      exitCode: data.exitCode ?? -1,
      missingBinary: data.missingBinary ?? '',
      errorSummary: data.errorSummary ?? '',
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
  } else {
    await ref.update({
      ...data,
      updatedAt: FieldValue.serverTimestamp(),
    });
  }
}

export async function getBuildJobRecord(
  uid: string,
  jobId: string
): Promise<Record<string, unknown> | null> {
  const snap = await firestoreDb
    .collection('users')
    .doc(uid)
    .collection('builds')
    .doc(jobId)
    .get();
  if (!snap.exists) return null;
  return { id: snap.id, ...(snap.data() ?? {}) };
}

export async function listUserBuildHistory(uid: string): Promise<Record<string, unknown>[]> {
  const snap = await firestoreDb
    .collection('users')
    .doc(uid)
    .collection('builds')
    .orderBy('createdAt', 'desc')
    .limit(50)
    .get();
  return snap.docs.map((d) => ({ id: d.id, ...d.data() }));
}

export async function listUserProjects(uid: string): Promise<Record<string, unknown>[]> {
  const snap = await firestoreDb
    .collection('users')
    .doc(uid)
    .collection('projects')
    .orderBy('updatedAt', 'desc')
    .limit(50)
    .get();
  return snap.docs.map((d) => ({ id: d.id, ...d.data() }));
}

export async function getUserProject(
  uid: string,
  projectId: string
): Promise<Record<string, unknown> | null> {
  const snap = await firestoreDb
    .collection('users')
    .doc(uid)
    .collection('projects')
    .doc(projectId)
    .get();
  if (!snap.exists) return null;
  return { id: snap.id, ...(snap.data() ?? {}) };
}

export async function deleteUserProject(uid: string, projectId: string): Promise<void> {
  await firestoreDb.collection('users').doc(uid).collection('projects').doc(projectId).delete();
}

export async function probeFirestoreHealth(): Promise<{ ok: boolean; latencyMs: number; message: string }> {
  const start = Date.now();
  try {
    await firestoreDb.collection('_diagnostics').limit(1).get();
    return {
      ok: true,
      latencyMs: Date.now() - start,
      message: `Connected to named database '${env.FIRESTORE_DATABASE_ID}'`,
    };
  } catch (err) {
    return {
      ok: false,
      latencyMs: Date.now() - start,
      message: err instanceof Error ? err.message : 'Firestore probe failed',
    };
  }
}
