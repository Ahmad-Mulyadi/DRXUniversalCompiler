import { Response } from 'express';
import { z } from 'zod';
import { AuthenticatedRequest } from '../middleware/auth';
import { getBuildJobRecord, listUserBuildHistory } from '../database/firestore';
import { readArtifactFromGcs } from '../storage/gcs';
import {
  BuildTargetKind,
  cancelCloudBuildJob,
  dispatchCloudBuildJob,
  refreshJobStatus,
} from '../services/cloudBuildService';

const StartBuildSchema = z.object({
  projectId: z.string().min(1).max(128),
  projectName: z.string().min(1).max(120).default('DRXProject'),
  projectType: z.string().default('ANDROID_KOTLIN'),
  compiler: z.string().default('Auto-Detect'),
  architecture: z.string().default('arm64-v8a'),
  buildType: z.string().default('DEBUG'),
  outputFormat: z.string().default('apk'),
  cppStandard: z.string().default('c++20'),
  optimizationLevel: z.string().default('-O2'),
  sampPreset: z.boolean().default(false),
  fqbn: z.string().optional(),
});

function resolveTarget(explicitTarget: BuildTargetKind | undefined, body: z.infer<typeof StartBuildSchema>): BuildTargetKind {
  if (explicitTarget) return explicitTarget;
  const c = body.compiler.toLowerCase();
  const fmt = body.outputFormat.toLowerCase();
  const type = body.projectType.toUpperCase();
  if (c.includes('arduino') || type.includes('ARDUINO') || fmt === 'hex') return 'arduino';
  if (c.includes('pawn') || type.includes('PAWN') || fmt === 'amx') return 'pawn';
  if (c.includes('clang') || type.includes('NATIVE') || type.includes('CLEO') || fmt === 'so') return 'native';
  if (type.includes('WEBSITE') || fmt === 'zip') return 'website';
  return 'android';
}

export function createBuildStarter(explicitTarget?: BuildTargetKind) {
  return async (req: AuthenticatedRequest, res: Response): Promise<void> => {
    const uid = req.uid!;
    const parsed = StartBuildSchema.safeParse(req.body ?? {});
    if (!parsed.success) {
      res.status(400).json({
        error: 'Invalid build request payload',
        details: parsed.error.flatten(),
      });
      return;
    }

    const body = parsed.data;
    const targetKind = resolveTarget(explicitTarget, body);

    const job = await dispatchCloudBuildJob({
      uid,
      projectId: body.projectId,
      projectName: body.projectName,
      targetKind,
      compiler: body.compiler,
      architecture: body.architecture,
      buildType: body.buildType,
      outputFormat: body.outputFormat,
      cppStandard: body.cppStandard,
      optimizationLevel: body.optimizationLevel,
      sampPreset: body.sampPreset,
      fqbn: body.fqbn,
    });

    res.status(202).json({
      jobId: job.jobId,
      cloudBuildId: job.cloudBuildId,
      status: job.status,
      stage: job.stage,
      target: targetKind,
    });
  };
}

export async function getBuildStatus(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const jobId = String(req.params.id ?? '');
  const live = await refreshJobStatus(uid, jobId);
  if (live) {
    res.json({
      jobId: live.jobId,
      cloudBuildId: live.cloudBuildId,
      status: live.status,
      stage: live.stage,
      exitCode: live.exitCode,
      outputFileName: live.outputFileName,
      artifactUrl: live.artifactUrl,
      missingBinary: live.missingBinary,
      errorSummary: live.errorSummary,
      durationMs: Date.now() - live.startedAtMs,
    });
    return;
  }

  const persisted = await getBuildJobRecord(uid, jobId);
  if (!persisted) {
    res.status(404).json({ error: 'Build job not found for user' });
    return;
  }
  res.json({
    jobId,
    status: persisted.status,
    stage: persisted.stageNumber ?? 1,
    exitCode: persisted.exitCode ?? -1,
    outputFileName: persisted.outputFileName ?? '',
    artifactUrl: persisted.artifactUrl ?? '',
    missingBinary: persisted.missingBinary ?? '',
    errorSummary: persisted.errorSummary ?? '',
    durationMs: persisted.durationMs ?? 0,
  });
}

export async function getBuildLogs(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const jobId = String(req.params.id ?? '');
  const live = await refreshJobStatus(uid, jobId);
  if (!live) {
    res.status(404).json({ error: 'Build job logs not found' });
    return;
  }
  res.json({ jobId, logs: live.logs });
}

export async function streamBuildLogs(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const jobId = String(req.params.id ?? '');
  const initial = await refreshJobStatus(uid, jobId);
  if (!initial) {
    res.status(404).json({ error: 'Build job logs not found' });
    return;
  }

  res.setHeader('Content-Type', 'text/event-stream');
  res.setHeader('Cache-Control', 'no-cache');
  res.setHeader('Connection', 'keep-alive');
  res.flushHeaders?.();

  let sentCount = 0;
  let closed = false;
  req.on('close', () => {
    closed = true;
  });

  const pushSnapshot = async (): Promise<boolean> => {
    if (closed) return true;
    const job = await refreshJobStatus(uid, jobId);
    if (!job) {
      res.write(`event: error\ndata: ${JSON.stringify({ error: 'Job disappeared' })}\n\n`);
      return true;
    }
    const newLines = job.logs.slice(sentCount);
    sentCount = job.logs.length;
    res.write(
      `data: ${JSON.stringify({
        jobId: job.jobId,
        status: job.status,
        stage: job.stage,
        exitCode: job.exitCode,
        lines: newLines,
      })}\n\n`
    );
    return ['SUCCESS', 'FAILED', 'CANCELLED'].includes(job.status);
  };

  if (await pushSnapshot()) {
    res.end();
    return;
  }

  const timer = setInterval(async () => {
    if (closed) {
      clearInterval(timer);
      return;
    }
    try {
      const done = await pushSnapshot();
      if (done) {
        clearInterval(timer);
        if (!closed) res.end();
      }
    } catch {
      clearInterval(timer);
      if (!closed) res.end();
    }
  }, 1500);
}

export async function cancelBuild(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const jobId = String(req.body?.jobId ?? '');
  if (!jobId) {
    res.status(400).json({ error: 'Missing jobId' });
    return;
  }
  const ok = await cancelCloudBuildJob(uid, jobId);
  if (!ok) {
    res.status(404).json({ error: 'Build job not found or already completed' });
    return;
  }
  res.json({ ok: true, jobId, status: 'CANCELLED' });
}

export async function getBuildHistory(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const history = await listUserBuildHistory(uid);
  res.json({ history });
}

export async function downloadBuildArtifact(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const jobId = String(req.params.id ?? '');
  const record = await getBuildJobRecord(uid, jobId);
  if (!record) {
    res.status(404).json({ error: 'Build record not found for user' });
    return;
  }

  const artifact = await readArtifactFromGcs(uid, jobId);
  if (!artifact) {
    res.status(404).json({ error: 'Compiled artifact not found in Cloud Storage.' });
    return;
  }

  res.setHeader('Content-Disposition', `attachment; filename="${artifact.fileName}"`);
  res.setHeader('Content-Type', 'application/octet-stream');
  res.send(artifact.buffer);
}
