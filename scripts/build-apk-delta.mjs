#!/usr/bin/env node
import fs from 'node:fs';
import crypto from 'node:crypto';
import zlib from 'node:zlib';

const MAGIC = Buffer.from('DDPATCH1', 'ascii');
const CHUNK = 4096;

function sha256Buf(buf) {
  return crypto.createHash('sha256').update(buf).digest();
}

function hashChunk(buf, offset) {
  let h = 0xcbf29ce484222325n;
  for (let i = 0; i < 64; i++) {
    const idx = offset + ((i * 63) & 4095);
    h ^= BigInt(buf[idx]);
    h = (h * 0x100000001b3n) & 0xffffffffffffffffn;
  }
  return h;
}

export function createApkDelta(oldBuf, newBuf) {
  const fromHash = sha256Buf(oldBuf);
  const toHash = sha256Buf(newBuf);

  // Build aligned chunk index of old APK
  const index = new Map();
  for (let off = 0; off + CHUNK <= oldBuf.length; off += CHUNK) {
    const h = hashChunk(oldBuf, off);
    if (!index.has(h)) index.set(h, off);
  }

  const ops = [];
  let pos = 0;
  let literalStart = 0;

  const flushLiteral = (endPos) => {
    if (endPos > literalStart) {
      const slice = newBuf.subarray(literalStart, endPos);
      const hdr = Buffer.alloc(5);
      hdr[0] = 1; // LITERAL
      hdr.writeUInt32BE(slice.length, 1);
      ops.push(hdr, slice);
    }
    literalStart = endPos;
  };

  while (pos + CHUNK <= newBuf.length) {
    const h = hashChunk(newBuf, pos);
    const oldStart = index.get(h);
    if (oldStart !== undefined && oldBuf.subarray(oldStart, oldStart + CHUNK).equals(newBuf.subarray(pos, pos + CHUNK))) {
      flushLiteral(pos);
      let matchLen = CHUNK;
      while (
        oldStart + matchLen < oldBuf.length &&
        pos + matchLen < newBuf.length &&
        oldBuf[oldStart + matchLen] === newBuf[pos + matchLen]
      ) {
        matchLen++;
      }
      const hdr = Buffer.alloc(9);
      hdr[0] = 0; // COPY
      hdr.writeUInt32BE(oldStart, 1);
      hdr.writeUInt32BE(matchLen, 5);
      ops.push(hdr);
      pos += matchLen;
      literalStart = pos;
    } else {
      pos += 64;
    }
  }
  flushLiteral(newBuf.length);

  const rawStream = Buffer.concat([MAGIC, fromHash, toHash, ...ops]);
  const compressed = zlib.gzipSync(rawStream, { level: 9 });
  return {
    patchBuffer: compressed,
    fromSha256: fromHash.toString('hex').toUpperCase(),
    toSha256: toHash.toString('hex').toUpperCase(),
    patchSha256: sha256Buf(compressed).toString('hex').toUpperCase(),
    patchSizeBytes: compressed.length,
    oldSizeBytes: oldBuf.length,
    newSizeBytes: newBuf.length
  };
}

export function verifyApkDelta(oldBuf, patchBuffer) {
  const raw = zlib.gunzipSync(patchBuffer);
  if (!raw.subarray(0, 8).equals(MAGIC)) throw new Error('Invalid patch magic');
  const expectedFrom = raw.subarray(8, 40);
  const expectedTo = raw.subarray(40, 72);
  if (!sha256Buf(oldBuf).equals(expectedFrom)) throw new Error('Base APK SHA-256 mismatch');

  const chunks = [];
  let cursor = 72;
  while (cursor < raw.length) {
    const op = raw[cursor++];
    if (op === 0) {
      const off = raw.readUInt32BE(cursor);
      const len = raw.readUInt32BE(cursor + 4);
      cursor += 8;
      chunks.push(oldBuf.subarray(off, off + len));
    } else if (op === 1) {
      const len = raw.readUInt32BE(cursor);
      cursor += 4;
      chunks.push(raw.subarray(cursor, cursor + len));
      cursor += len;
    } else {
      throw new Error(`Unknown op ${op}`);
    }
  }
  const reconstructed = Buffer.concat(chunks);
  if (!sha256Buf(reconstructed).equals(expectedTo)) {
    throw new Error('Reconstructed APK SHA-256 mismatch');
  }
  return reconstructed;
}

if (import.meta.url === `file://${process.argv[1]}` || process.argv[1]?.endsWith('build-apk-delta.mjs')) {
  const [, , oldPath, newPath, outPath] = process.argv;
  if (!oldPath || !newPath || !outPath) {
    console.error('Usage: node build-apk-delta.mjs <old.apk> <new.apk> <out.ddp>');
    process.exit(1);
  }
  const oldBuf = fs.readFileSync(oldPath);
  const newBuf = fs.readFileSync(newPath);
  const res = createApkDelta(oldBuf, newBuf);
  const check = verifyApkDelta(oldBuf, res.patchBuffer);
  if (!check.equals(newBuf)) throw new Error('Verification failed');
  fs.writeFileSync(outPath, res.patchBuffer);
  console.log(JSON.stringify({
    fromSha256: res.fromSha256,
    toSha256: res.toSha256,
    patchSha256: res.patchSha256,
    patchSizeBytes: res.patchSizeBytes,
    newSizeBytes: res.newSizeBytes,
    savedPct: Math.round((1 - res.patchSizeBytes / res.newSizeBytes) * 1000) / 10
  }, null, 2));
}
