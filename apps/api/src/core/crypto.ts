import crypto from 'node:crypto';
import jwt from 'jsonwebtoken';
import type { AccessTokenPayload } from './types.js';

export function generateNumericOtp(digits = 6): string {
  const max = 10 ** digits;
  const num = crypto.randomInt(0, max);
  return num.toString().padStart(digits, '0');
}

export function hmacOtp(email: string, otp: string, pepper: string): string {
  return crypto
    .createHmac('sha256', pepper)
    .update(`${email.toLowerCase()}:${otp}`)
    .digest('hex');
}

export function verifyOtpHmac(email: string, otp: string, expectedHex: string, pepper: string): boolean {
  const actual = Buffer.from(hmacOtp(email, otp, pepper), 'hex');
  const expected = Buffer.from(expectedHex, 'hex');
  if (actual.length !== expected.length) return false;
  return crypto.timingSafeEqual(actual, expected);
}

export function generateOpaqueToken(bytes = 32): string {
  return crypto.randomBytes(bytes).toString('base64url');
}

export function sha256Hex(value: string): string {
  return crypto.createHash('sha256').update(value).digest('hex');
}

export function maskAndHashIp(ip: string, pepper: string): string {
  return crypto.createHmac('sha256', pepper).update(ip).digest('hex').slice(0, 16);
}

export function signAccessToken(payload: AccessTokenPayload, secret: string, expiresInSeconds = 900): string {
  return jwt.sign(payload, secret, { algorithm: 'HS256', expiresIn: expiresInSeconds });
}

export function verifyAccessToken(token: string, secret: string): AccessTokenPayload {
  return jwt.verify(token, secret, { algorithms: ['HS256'] }) as AccessTokenPayload;
}
