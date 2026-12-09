import { z } from 'zod';

const EnvSchema = z.object({
  PORT: z.coerce.number().int().positive().default(8080),
  GCP_PROJECT_ID: z.string().min(1).default('derrexblog-471614'),
  GCP_REGION: z.string().min(1).default('us-central1'),
  GCS_BUCKET_NAME: z.string().min(1).default('drx-universal-compiler-artifacts-derrexblog-471614'),
  FIRESTORE_DATABASE_ID: z
    .string()
    .min(1)
    .default('ai-studio-android-drxunive-b8424a65-2335-4c95-9a33-2b0626d4147c'),
  WORKER_IMAGE_URI: z
    .string()
    .min(1)
    .default('us-central1-docker.pkg.dev/derrexblog-471614/drx-workers/drx-build-worker:3.0.0'),
  MAX_UPLOAD_MB: z.coerce.number().int().min(1).max(250).default(50),
  ALLOWED_ORIGINS: z.string().default('*'),
});

export const env = EnvSchema.parse(process.env);
