import { Response } from 'express';
import { AuthenticatedRequest } from '../middleware/auth';
import { deleteUserProject, getUserProject, listUserProjects } from '../database/firestore';
import { uploadProjectZipToGcs } from '../storage/gcs';
import { validateProjectZip } from '../workers/zipValidator';

export async function getProjects(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const projects = await listUserProjects(uid);
  res.json({ projects });
}

export async function getProjectById(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const projectId = String(req.params.id ?? '');
  const project = await getUserProject(uid, projectId);
  if (!project) {
    res.status(404).json({ error: 'Project not found' });
    return;
  }
  res.json({ project });
}

export async function removeProjectById(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const projectId = String(req.params.id ?? '');
  await deleteUserProject(uid, projectId);
  res.json({ ok: true, deleted: projectId });
}

export async function importProjectZip(req: AuthenticatedRequest, res: Response): Promise<void> {
  const uid = req.uid!;
  const projectId = String(req.body?.projectId ?? '').trim();
  const file = req.file;

  if (!projectId) {
    res.status(400).json({ error: 'Missing projectId field' });
    return;
  }
  if (!file || !file.buffer) {
    res.status(400).json({ error: 'Missing multipart ZIP archive field (archive)' });
    return;
  }

  try {
    const zipReport = validateProjectZip(file.buffer);
    const sourceGcsUri = await uploadProjectZipToGcs(uid, projectId, file.buffer);
    res.json({
      ok: true,
      projectId,
      sourceGcsUri,
      fileCount: zipReport.fileCount,
      totalUncompressedBytes: zipReport.totalUncompressedBytes,
      detectedLanguages: zipReport.detectedLanguages,
    });
  } catch (err) {
    const msg = err instanceof Error ? err.message : 'ZIP validation failed';
    res.status(400).json({ error: msg, code: 'INVALID_ARCHIVE' });
  }
}
