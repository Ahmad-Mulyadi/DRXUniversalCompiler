import AdmZip from 'adm-zip';

export interface ValidatedZipReport {
  fileCount: number;
  totalUncompressedBytes: number;
  detectedLanguages: string[];
  entryPaths: string[];
}

const MAX_ENTRIES = 2500;
const MAX_UNCOMPRESSED_BYTES = 180 * 1024 * 1024;

export function validateProjectZip(buffer: Buffer): ValidatedZipReport {
  if (!buffer || buffer.length === 0) {
    throw new Error('Uploaded ZIP archive is empty.');
  }

  const zip = new AdmZip(buffer);
  const entries = zip.getEntries();

  if (entries.length === 0) {
    throw new Error('Uploaded ZIP archive contains no entries.');
  }
  if (entries.length > MAX_ENTRIES) {
    throw new Error(`ZIP archive exceeds maximum entry count (${MAX_ENTRIES}).`);
  }

  let totalBytes = 0;
  const languages = new Set<string>();
  const entryPaths: string[] = [];

  for (const entry of entries) {
    const rawName = entry.entryName;

    if (
      rawName.includes('\0') ||
      rawName.startsWith('/') ||
      rawName.startsWith('\\') ||
      /^[a-zA-Z]:/.test(rawName)
    ) {
      throw new Error(`Security violation: unsafe absolute or null path '${rawName}'`);
    }

    const normalized = rawName.replace(/\\/g, '/');
    const segments = normalized.split('/');
    if (segments.some((s) => s === '..')) {
      throw new Error(`Security violation: Zip-Slip traversal entry '${rawName}'`);
    }

    const size = Math.max(0, entry.header.size || 0);
    totalBytes += size;
    if (totalBytes > MAX_UNCOMPRESSED_BYTES) {
      throw new Error('Security violation: ZIP archive exceeds uncompressed size limit (zip bomb guard).');
    }

    if (!entry.isDirectory) {
      entryPaths.push(normalized);
      const lower = normalized.toLowerCase();
      if (lower.endsWith('.kt') || lower.endsWith('.kts')) languages.add('Kotlin');
      else if (lower.endsWith('.java')) languages.add('Java');
      else if (lower.endsWith('.cpp') || lower.endsWith('.cc') || lower.endsWith('.cxx')) languages.add('C++');
      else if (lower.endsWith('.c') || lower.endsWith('.h')) languages.add('C');
      else if (lower.endsWith('.pwn') || lower.endsWith('.inc') || lower.endsWith('.pawn')) languages.add('Pawn');
      else if (lower.endsWith('.ino')) languages.add('Arduino');
      else if (lower.endsWith('.html') || lower.endsWith('.css') || lower.endsWith('.js')) languages.add('Web');
    }
  }

  return {
    fileCount: entryPaths.length,
    totalUncompressedBytes: totalBytes,
    detectedLanguages: Array.from(languages),
    entryPaths: entryPaths.slice(0, 200),
  };
}
