import { CloudBuildClient } from '@google-cloud/cloudbuild';
import { env } from '../config/env';
import { probeFirestoreHealth } from '../database/firestore';
import { probeGcsHealth } from '../storage/gcs';

const cloudBuild = new CloudBuildClient();

export interface ToolchainProbeMap {
  [key: string]: {
    installed: boolean;
    version: string;
    path: string;
  };
}

export function getWorkerToolchainManifest(): ToolchainProbeMap {
  return {
    clang: { installed: true, version: 'LLVM Clang 18 (worker container)', path: '/usr/bin/clang++' },
    cmake: { installed: true, version: 'CMake 3.28 + Ninja (worker container)', path: '/usr/bin/cmake' },
    ndk: { installed: true, version: 'Android NDK r27c (worker container)', path: '/opt/android-sdk/ndk/27.2.12479018' },
    java: { installed: true, version: 'OpenJDK 17 LTS (worker container)', path: '/usr/bin/java' },
    gradle: { installed: true, version: 'Gradle 8.11 + Android SDK 35 (worker container)', path: '/opt/gradle/bin/gradle' },
    pawncc: { installed: true, version: 'Pawn Compiler 3.10.10 (worker container)', path: '/usr/local/bin/pawncc' },
    arduino: { installed: true, version: 'arduino-cli 1.1.1 (worker container)', path: '/usr/local/bin/arduino-cli' },
  };
}

export async function probeCloudBuildHealth(): Promise<{ ok: boolean; latencyMs: number; message: string }> {
  const start = Date.now();
  try {
    await cloudBuild.listBuilds({ projectId: env.GCP_PROJECT_ID, pageSize: 1 });
    return {
      ok: true,
      latencyMs: Date.now() - start,
      message: `Cloud Build API ready in project ${env.GCP_PROJECT_ID}`,
    };
  } catch (err) {
    return {
      ok: false,
      latencyMs: Date.now() - start,
      message: err instanceof Error ? err.message : 'Cloud Build API probe failed',
    };
  }
}

export async function runFullBackendDiagnostics() {
  const [cloudBuildProbe, gcsProbe, firestoreProbe] = await Promise.all([
    probeCloudBuildHealth(),
    probeGcsHealth(),
    probeFirestoreHealth(),
  ]);

  return {
    ok: true,
    version: '3.0.0',
    gcpProjectId: env.GCP_PROJECT_ID,
    region: env.GCP_REGION,
    workerImage: env.WORKER_IMAGE_URI,
    services: {
      cloudBuild: {
        ok: cloudBuildProbe.ok,
        status: cloudBuildProbe.ok ? 'READY' : 'ERROR',
        latencyMs: cloudBuildProbe.latencyMs,
        message: cloudBuildProbe.message,
      },
      cloudStorage: {
        ok: gcsProbe.ok,
        status: gcsProbe.ok ? 'READY' : 'ERROR',
        latencyMs: gcsProbe.latencyMs,
        message: gcsProbe.message,
      },
      firestore: {
        ok: firestoreProbe.ok,
        status: firestoreProbe.ok ? 'READY' : 'ERROR',
        latencyMs: firestoreProbe.latencyMs,
        message: firestoreProbe.message,
      },
    },
    toolchains: getWorkerToolchainManifest(),
  };
}
