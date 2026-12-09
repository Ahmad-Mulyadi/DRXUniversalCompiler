import { Router } from 'express';
import { requireFirebaseAuth } from '../middleware/auth';
import { uploadArchiveMiddleware } from '../middleware/uploadLimit';
import {
  getBackendStatus,
  getCompilerVersions,
  getHealth,
  getToolchains,
  postCompilerDiagnostics,
} from '../controllers/healthController';
import {
  getProjectById,
  getProjects,
  importProjectZip,
  removeProjectById,
} from '../controllers/projectController';
import {
  cancelBuild,
  createBuildStarter,
  downloadBuildArtifact,
  getBuildHistory,
  getBuildLogs,
  getBuildStatus,
  streamBuildLogs,
} from '../controllers/buildController';

export const apiRouter = Router();

// Public health probe
apiRouter.get('/health', getHealth);

// Authenticated Cloud Run, Cloud Build, GCS & Firestore endpoints
apiRouter.get('/backend/status', requireFirebaseAuth, getBackendStatus);
apiRouter.get('/toolchains', requireFirebaseAuth, getToolchains);
apiRouter.get('/compiler/versions', requireFirebaseAuth, getCompilerVersions);
apiRouter.post('/compiler/diagnostics', requireFirebaseAuth, postCompilerDiagnostics);

// User-scoped projects
apiRouter.get('/projects', requireFirebaseAuth, getProjects);
apiRouter.get('/projects/:id', requireFirebaseAuth, getProjectById);
apiRouter.delete('/projects/:id', requireFirebaseAuth, removeProjectById);
apiRouter.post(
  '/projects/import',
  requireFirebaseAuth,
  uploadArchiveMiddleware.single('archive'),
  importProjectZip
);

// Unified and language-specific Cloud Build endpoints
apiRouter.post('/build/start', requireFirebaseAuth, createBuildStarter());
apiRouter.post('/android/build', requireFirebaseAuth, createBuildStarter('android'));
apiRouter.post('/native/compile', requireFirebaseAuth, createBuildStarter('native'));
apiRouter.post('/pawn/compile', requireFirebaseAuth, createBuildStarter('pawn'));
apiRouter.post('/arduino/compile', requireFirebaseAuth, createBuildStarter('arduino'));
apiRouter.post('/website/build', requireFirebaseAuth, createBuildStarter('website'));

apiRouter.get('/build/status/:id', requireFirebaseAuth, getBuildStatus);
apiRouter.get('/build/logs/:id', requireFirebaseAuth, getBuildLogs);
apiRouter.get('/build/logs/:id/stream', requireFirebaseAuth, streamBuildLogs);
apiRouter.post('/build/cancel', requireFirebaseAuth, cancelBuild);
apiRouter.get('/build/history', requireFirebaseAuth, getBuildHistory);
apiRouter.get('/build/download/:id', requireFirebaseAuth, downloadBuildArtifact);
