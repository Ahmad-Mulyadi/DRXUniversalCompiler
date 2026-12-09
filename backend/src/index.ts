import http from 'node:http';
import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import { WebSocketServer } from 'ws';
import { env } from './config/env';
import { apiRouter } from './routes/api';
import { errorHandler } from './middleware/errorHandler';
import { firebaseAuth } from './database/firestore';

const app = express();

app.use(helmet());
app.use(
  cors({
    origin: env.ALLOWED_ORIGINS === '*' ? true : env.ALLOWED_ORIGINS.split(',').map((s) => s.trim()),
  })
);
app.use(express.json({ limit: '2mb' }));

app.use('/api', apiRouter);
app.use(errorHandler);

const server = http.createServer(app);
const wss = new WebSocketServer({ server, path: '/ws/logs' });

wss.on('connection', async (socket, req) => {
  const header = req.headers.authorization;
  if (!header || !header.startsWith('Bearer ')) {
    socket.close(1008, 'Unauthorized: Firebase ID token required');
    return;
  }
  const token = header.slice('Bearer '.length).trim();
  try {
    const decoded = await firebaseAuth.verifyIdToken(token);
    socket.send(`[DRX-CLOUD] Authenticated log stream connected for ${decoded.email ?? decoded.uid}`);
  } catch {
    socket.close(1008, 'Invalid Firebase ID token');
  }
});

server.listen(env.PORT, () => {
  console.log(`DRX Universal Compiler Backend v3.0.0 listening on port ${env.PORT}`);
});
