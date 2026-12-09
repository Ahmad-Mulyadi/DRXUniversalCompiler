import { Request, Response } from 'express';
import { env } from '../config/env';
import { getWorkerToolchainManifest, runFullBackendDiagnostics } from '../services/diagnosticsService';

export async function getHealth(_req: Request, res: Response): Promise<void> {
  res.json({
    ok: true,
    status: 'ONLINE',
    service: 'DRX Universal Compiler Backend',
    version: '3.0.0',
    mode: 'cloud-run-cloud-build',
    region: env.GCP_REGION,
    timestamp: new Date().toISOString(),
  });
}

export async function getBackendStatus(_req: Request, res: Response): Promise<void> {
  const report = await runFullBackendDiagnostics();
  res.json(report);
}

export async function getToolchains(_req: Request, res: Response): Promise<void> {
  res.json(getWorkerToolchainManifest());
}

export async function getCompilerVersions(_req: Request, res: Response): Promise<void> {
  res.json({
    workerImage: env.WORKER_IMAGE_URI,
    toolchains: getWorkerToolchainManifest(),
  });
}

export async function postCompilerDiagnostics(req: Request, res: Response): Promise<void> {
  const { target = 'all' } = (req.body ?? {}) as { target?: string };
  const report = await runFullBackendDiagnostics();
  res.json({ target, ...report });
}
