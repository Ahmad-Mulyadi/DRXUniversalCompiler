import { CloudBuildClient } from '@google-cloud/cloudbuild';
import { v4 as uuidv4 } from 'uuid';
import { env } from '../config/env';
import {
  artifactPrefix,
  buildLogObjectPath,
  readBuildLogFromGcs,
  sourceArchivePath,
} from '../storage/gcs';
import { saveBuildJobRecord } from '../database/firestore';

const cloudBuild = new CloudBuildClient();

export type BuildTargetKind = 'android' | 'native' | 'pawn' | 'arduino' | 'website';

export interface StartCloudBuildInput {
  uid: string;
  projectId: string;
  projectName: string;
  targetKind: BuildTargetKind;
  compiler: string;
  architecture: string;
  buildType: string;
  outputFormat: string;
  cppStandard: string;
  optimizationLevel: string;
  sampPreset: boolean;
  fqbn?: string;
}

export interface LiveJobRecord {
  jobId: string;
  uid: string;
  projectId: string;
  cloudBuildId: string;
  status: string;
  stage: number;
  exitCode: number | null;
  startedAtMs: number;
  outputFileName: string;
  artifactUrl: string;
  missingBinary: string;
  errorSummary: string;
  logs: string[];
}

const activeJobs = new Map<string, LiveJobRecord>();

export async function dispatchCloudBuildJob(input: StartCloudBuildInput): Promise<LiveJobRecord> {
  const jobId = `drx_${uuidv4().slice(0, 12)}`;
  const srcPath = sourceArchivePath(input.uid, input.projectId);
  const outPrefix = artifactPrefix(input.uid, jobId);
  const logPath = buildLogObjectPath(input.uid, jobId);
  const gcsSource = `gs://${env.GCS_BUCKET_NAME}/${srcPath}`;
  const gcsOutDir = `gs://${env.GCS_BUCKET_NAME}/${outPrefix}`;
  const gcsLogObj = `gs://${env.GCS_BUCKET_NAME}/${logPath}`;

  const scriptName = `/opt/drx/scripts/build-${input.targetKind}.sh`;
  const sanitize = (v: string, fallback: string) =>
    v.replace(/[^a-zA-Z0-9._:+/-]/g, '').slice(0, 80) || fallback;

  const job: LiveJobRecord = {
    jobId,
    uid: input.uid,
    projectId: input.projectId,
    cloudBuildId: '',
    status: 'QUEUED',
    stage: 1,
    exitCode: null,
    startedAtMs: Date.now(),
    outputFileName: '',
    artifactUrl: '',
    missingBinary: '',
    errorSummary: '',
    logs: [
      `[DRX-CLOUD] Job ${jobId} queued for Cloud Build target=${input.targetKind}`,
      `[DRX-CLOUD] Source archive: ${gcsSource}`,
    ],
  };
  activeJobs.set(jobId, job);

  await saveBuildJobRecord(
    input.uid,
    jobId,
    {
      projectId: input.projectId,
      projectName: input.projectName,
      compilerVersion: input.compiler,
      architecture: input.architecture,
      outputFormat: input.outputFormat,
      status: 'QUEUED',
      stageNumber: 1,
      exitCode: -1,
    },
    true
  );

  // Submit async Cloud Build job without blocking HTTP response
  const [operation] = await cloudBuild.createBuild({
    projectId: env.GCP_PROJECT_ID,
    build: {
      timeout: { seconds: 1200 },
      tags: ['drx-universal-compiler', input.targetKind, input.uid.slice(0, 16)],
      steps: [
        {
          id: 'DOWNLOADING_SOURCE',
          name: 'gcr.io/cloud-builders/gsutil',
          args: ['cp', gcsSource, '/workspace/source.zip'],
        },
        {
          id: 'COMPILING',
          name: env.WORKER_IMAGE_URI,
          entrypoint: 'bash',
          env: [
            `DRX_JOB_ID=${jobId}`,
            `DRX_PROJECT_NAME=${sanitize(input.projectName, 'DRXProject')}`,
            `DRX_TARGET=${input.targetKind}`,
            `DRX_COMPILER=${sanitize(input.compiler, 'auto')}`,
            `DRX_ARCH=${sanitize(input.architecture, 'arm64-v8a')}`,
            `DRX_BUILD_TYPE=${sanitize(input.buildType, 'DEBUG')}`,
            `DRX_OUTPUT_FORMAT=${sanitize(input.outputFormat, 'apk')}`,
            `DRX_CPP_STD=${sanitize(input.cppStandard, 'c++20')}`,
            `DRX_OPT_LEVEL=${sanitize(input.optimizationLevel, '-O2')}`,
            `DRX_SAMP_PRESET=${input.sampPreset ? 'true' : 'false'}`,
            `DRX_FQBN=${sanitize(input.fqbn ?? 'arduino:avr:uno', 'arduino:avr:uno')}`,
          ],
          args: [
            '-c',
            `set -o pipefail; mkdir -p /workspace/src /workspace/out && unzip -q -o /workspace/source.zip -d /workspace/src && bash ${scriptName} /workspace/src /workspace/out 2>&1 | tee /workspace/build.log; EXIT_CODE=\${PIPESTATUS[0]}; echo "DRX_EXIT_CODE=$EXIT_CODE" >> /workspace/build.log; exit $EXIT_CODE`,
          ],
        },
        {
          id: 'UPLOADING_ARTIFACTS',
          name: 'gcr.io/cloud-builders/gsutil',
          entrypoint: 'bash',
          args: [
            '-c',
            `gsutil cp /workspace/build.log ${gcsLogObj} || true; if [ -n "$(ls -A /workspace/out 2>/dev/null)" ]; then gsutil -m cp -r /workspace/out/* ${gcsOutDir}; fi`,
          ],
        },
      ],
    },
  });

  const metadata = operation.metadata as { build?: { id?: string } } | undefined;
  const cloudBuildId = metadata?.build?.id ?? '';
  job.cloudBuildId = cloudBuildId;
  job.status = 'PREPARING';
  job.stage = 2;
  job.logs.push(`[DRX-CLOUD] Cloud Build ID assigned: ${cloudBuildId}`);

  await saveBuildJobRecord(
    input.uid,
    jobId,
    {
      status: 'PREPARING',
      stageNumber: 2,
      cloudBuildId,
      gcsSourceUri: gcsSource,
    },
    false
  );

  return job;
}

function mapCloudBuildStatus(
  cbStatus: string,
  steps: Array<{ id?: string | null; status?: string | null }> = []
): { status: string; stage: number } {
  const activeStep = steps.find((s) => s.status === 'WORKING');
  if (cbStatus === 'QUEUED' || cbStatus === 'PENDING') {
    return { status: 'QUEUED', stage: 1 };
  }
  if (cbStatus === 'WORKING') {
    if (activeStep?.id === 'DOWNLOADING_SOURCE') return { status: 'DOWNLOADING_SOURCE', stage: 3 };
    if (activeStep?.id === 'UPLOADING_ARTIFACTS') return { status: 'UPLOADING_ARTIFACTS', stage: 10 };
    return { status: 'COMPILING', stage: 6 };
  }
  if (cbStatus === 'SUCCESS') return { status: 'SUCCESS', stage: 11 };
  if (cbStatus === 'CANCELLED') return { status: 'CANCELLED', stage: 6 };
  return { status: 'FAILED', stage: 6 };
}

export function detectExit127FromLogs(logs: string[]): { isExit127: boolean; missingBinary: string } {
  for (const line of logs) {
    const match1 = line.match(/([^\s:]+):\s*(?:command )?not found/i);
    if (match1) return { isExit127: true, missingBinary: match1[1] };
    if (line.includes('DRX_EXIT_CODE=127') || line.includes('exit code 127')) {
      return { isExit127: true, missingBinary: 'toolchain_binary' };
    }
  }
  return { isExit127: false, missingBinary: '' };
}

export async function refreshJobStatus(uid: string, jobId: string): Promise<LiveJobRecord | null> {
  const job = activeJobs.get(jobId);
  if (!job || job.uid !== uid) return null;

  if (job.cloudBuildId && !['SUCCESS', 'FAILED', 'CANCELLED'].includes(job.status)) {
    try {
      const [build] = await cloudBuild.getBuild({
        projectId: env.GCP_PROJECT_ID,
        id: job.cloudBuildId,
      });
      const cbStatus = String(build.status ?? 'WORKING');
      const mapped = mapCloudBuildStatus(cbStatus, build.steps ?? []);
      job.status = mapped.status;
      job.stage = mapped.stage;

      const gcsLines = await readBuildLogFromGcs(uid, jobId);
      if (gcsLines.length > 0) {
        job.logs = gcsLines;
      }

      if (cbStatus === 'SUCCESS') {
        job.exitCode = 0;
        job.artifactUrl = `/api/build/download/${jobId}`;
      } else if (['FAILURE', 'INTERNAL_ERROR', 'TIMEOUT', 'EXPIRED'].includes(cbStatus)) {
        const exit127 = detectExit127FromLogs(job.logs);
        job.exitCode = exit127.isExit127 ? 127 : 1;
        job.missingBinary = exit127.missingBinary;
        job.errorSummary = exit127.isExit127
          ? `Exit 127: missing binary '${exit127.missingBinary}' in worker PATH`
          : build.statusDetail || `Cloud Build failed (${cbStatus})`;
      } else if (cbStatus === 'CANCELLED') {
        job.exitCode = 130;
      }

      await saveBuildJobRecord(
        uid,
        jobId,
        {
          status: job.status,
          stageNumber: job.stage,
          exitCode: job.exitCode ?? -1,
          durationMs: Date.now() - job.startedAtMs,
          artifactUrl: job.artifactUrl,
          missingBinary: job.missingBinary,
          errorSummary: job.errorSummary,
        },
        false
      );
    } catch (err) {
      job.logs.push(`[DRX-CLOUD] Status poll error: ${err instanceof Error ? err.message : String(err)}`);
    }
  }

  return job;
}

export async function cancelCloudBuildJob(uid: string, jobId: string): Promise<boolean> {
  const job = activeJobs.get(jobId);
  if (!job || job.uid !== uid) return false;
  if (job.cloudBuildId) {
    await cloudBuild.cancelBuild({
      projectId: env.GCP_PROJECT_ID,
      id: job.cloudBuildId,
    });
  }
  job.status = 'CANCELLED';
  job.exitCode = 130;
  await saveBuildJobRecord(uid, jobId, { status: 'CANCELLED', exitCode: 130 }, false);
  return true;
}
