import { Request, Response, NextFunction } from 'express';

export function errorHandler(
  err: unknown,
  _req: Request,
  res: Response,
  _next: NextFunction
): void {
  const message = err instanceof Error ? err.message : 'Internal server error';
  const status = message.includes('File too large') ? 413 : 500;
  res.status(status).json({
    error: message,
    code: status === 413 ? 'PAYLOAD_TOO_LARGE' : 'INTERNAL_ERROR',
  });
}
