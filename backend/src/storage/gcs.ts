import { Storage } from '@google-cloud/storage';
import { env } from '../config/env';

const storage = new Storage({ projectId: env.GCP_PROJECT_ID });

export function getBucket() {
  return storage.bucket(env.GCS_BUCKET_NAME);
}

export function sourceArchivePath(uid: string, projectId: string): string {
  const safeUid = uid.replace(/[^a-zA-Z0-9._-]/g, '_');
  const safeProj = projectId.replace(/[^a-zA-Z0-9._-]/g, '_');
  return `users/${safeUid}/projects/${safeProj}/source.zip`;
}

export function artifactPrefix(uid: string, jobId: string): string {
  const safeUid = uid.replace(/[^a-zA-Z0-9._-]/g, '_');
  const safeJob = jobId.replace(/[^a-zA-Z0-9._-]/g, '_');
  return `users/${safeUid}/builds/${safeJob}/output/`;
}

export function buildLogObjectPath(uid: string, jobId: string): string {
  const safeUid = uid.replace(/[^a-zA-Z0-9._-]/g, '_');
  const safeJob = jobId.replace(/[^a-zA-Z0-9._-]/g, '_');
  return `users/${safeUid}/builds/${safeJob}/build.log`;
}

export async function uploadProjectZipToGcs(
  uid: string,
  projectId: string,
  zipBuffer: Buffer
): Promise<string> {
  const objectPath = sourceArchivePath(uid, projectId);
  const file = getBucket().file(objectPath);
  await file.save(zipBuffer, {
    contentType: 'application/zip',
    resumable: false,
  });
  return `gs://${env.GCS_BUCKET_NAME}/${objectPath}`;
}

export async function readArtifactFromGcs(
  uid: string,
  jobId: string
): Promise<{ fileName: string; buffer: Buffer } | null> {
  const prefix = artifactPrefix(uid, jobId);
  const [files] = await getBucket().getFiles({ prefix });
  const target = files.find((f) => !f.name.endsWith('/') && !f.name.endsWith('.sha256'));
  if (!target) return null;
  const [buffer] = await target.download();
  const fileName = target.name.split('/').pop() || `artifact_${jobId}`;
  return { fileName, buffer };
}

export async function readBuildLogFromGcs(uid: string, jobId: string): Promise<string[]> {
  const file = getBucket().file(buildLogObjectPath(uid, jobId));
  const [exists] = await file.exists();
  if (!exists) return [];
  const [buf] = await file.download();
  return buf.toString('utf8').split(/\r?\n/).filter((line) => line.length > 0);
}

export async function probeGcsHealth(): Promise<{ ok: boolean; latencyMs: number; message: string }> {
  const start = Date.now();
  try {
    const [exists] = await getBucket().exists();
    return {
      ok: exists,
      latencyMs: Date.now() - start,
      message: exists
        ? `Bucket gs://${env.GCS_BUCKET_NAME} reachable`
        : `Bucket gs://${env.GCS_BUCKET_NAME} does not exist or is inaccessible`,
    };
  } catch (err) {
    return {
      ok: false,
      latencyMs: Date.now() - start,
      message: err instanceof Error ? err.message : 'Cloud Storage probe failed',
    };
  }
}
