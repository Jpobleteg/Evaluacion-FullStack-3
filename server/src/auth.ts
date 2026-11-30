import { createHmac, scryptSync, timingSafeEqual } from "node:crypto";
import type { NextFunction, Request, Response } from "express";
import { pool } from "./db.js";

export type UserRole = "Administrador" | "Vendedor" | "Cliente";
type AuthUser = { run: string; email: string; role: UserRole; name: string };
type TokenPayload = AuthUser & { exp: number };
const secret = process.env.AUTH_SECRET ?? "local-development-secret-change-before-deploy";

declare global {
  namespace Express {
    interface Request { authUser?: AuthUser }
  }
}

function sign(value: string): string {
  return createHmac("sha256", secret).update(value).digest("base64url");
}

export function verifyPassword(password: string, storedHash: string): boolean {
  const [salt, expectedHex] = storedHash.split(":");
  if (!salt || !expectedHex) return false;
  const expected = Buffer.from(expectedHex, "hex");
  const actual = scryptSync(password, salt, expected.length);
  return expected.length === actual.length && timingSafeEqual(expected, actual);
}

export function createToken(user: AuthUser): string {
  const header = Buffer.from(JSON.stringify({ alg: "HS256", typ: "JWT" })).toString("base64url");
  const payload = Buffer.from(JSON.stringify({ ...user, exp: Math.floor(Date.now() / 1000) + 8 * 60 * 60 })).toString("base64url");
  const unsigned = `${header}.${payload}`;
  return `${unsigned}.${sign(unsigned)}`;
}

export function authenticate(request: Request, response: Response, next: NextFunction): void {
  const token = request.header("authorization")?.replace(/^Bearer\s+/i, "");
  if (!token) {
    response.status(401).json({ error: "Debes iniciar sesión para realizar esta acción." });
    return;
  }
  const parts = token.split(".");
  if (parts.length !== 3) {
    response.status(401).json({ error: "La sesión no es válida." });
    return;
  }
  const unsigned = `${parts[0]}.${parts[1]}`;
  const actual = Buffer.from(parts[2] ?? "");
  const expected = Buffer.from(sign(unsigned));
  if (actual.length !== expected.length || !timingSafeEqual(actual, expected)) {
    response.status(401).json({ error: "La sesión no es válida." });
    return;
  }
  try {
    const payload = JSON.parse(Buffer.from(parts[1]!, "base64url").toString("utf8")) as TokenPayload;
    if (payload.exp <= Math.floor(Date.now() / 1000)) {
      response.status(401).json({ error: "La sesión venció. Inicia sesión nuevamente." });
      return;
    }
    request.authUser = payload;
    next();
  } catch {
    response.status(401).json({ error: "La sesión no es válida." });
  }
}

export function authorize(...roles: UserRole[]) {
  return (request: Request, response: Response, next: NextFunction): void => {
    if (!request.authUser || !roles.includes(request.authUser.role)) {
      response.status(403).json({ error: "Tu rol no tiene permiso para esta acción." });
      return;
    }
    next();
  };
}

export async function login(email: string, password: string): Promise<{ token: string; user: Omit<AuthUser, "email"> & { email: string } } | null> {
  const result = await pool.query(
    "SELECT run, first_name, last_name, email, password_hash, role FROM users WHERE lower(email) = lower($1)", [email],
  );
  const row = result.rows[0];
  if (!row || !verifyPassword(password, row.password_hash)) return null;
  const user: AuthUser = {
    run: row.run,
    email: row.email,
    role: row.role,
    name: `${row.first_name} ${row.last_name}`.trim(),
  };
  return { token: createToken(user), user };
}
