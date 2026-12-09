import { Request, Response, NextFunction } from 'express';
import { firebaseAuth } from '../database/firestore';

export interface AuthenticatedRequest extends Request {
  uid?: string;
  userEmail?: string;
}

export async function requireFirebaseAuth(
  req: AuthenticatedRequest,
  res: Response,
  next: NextFunction
): Promise<void> {
  const header = req.headers.authorization;
  if (!header || !header.startsWith('Bearer ')) {
    res.status(401).json({
      error: 'Unauthorized: missing Firebase ID Bearer token.',
      code: 'AUTH_MISSING',
    });
    return;
  }

  const token = header.slice('Bearer '.length).trim();
  if (!token) {
    res.status(401).json({
      error: 'Unauthorized: empty Bearer token.',
      code: 'AUTH_EMPTY',
    });
    return;
  }

  try {
    const decoded = await firebaseAuth.verifyIdToken(token);
    req.uid = decoded.uid;
    req.userEmail = decoded.email ?? '';
    next();
  } catch (err) {
    const message = err instanceof Error ? err.message : 'Invalid token';
    res.status(401).json({
      error: `Unauthorized: Firebase ID token verification failed (${message})`,
      code: 'AUTH_INVALID',
    });
  }
}
