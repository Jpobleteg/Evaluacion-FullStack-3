import { notificar } from "./db.ts";

interface SessionUser {
  run: string;
  nombre: string;
  apellidos: string;
  correo: string;
  fechaNacimiento: string;
  tipo: string;
  region: string;
  comuna: string;
  direccion: string;
  codigoPromo: string;
  tortaGratisAnio: number | null;
  telefono: string;
  preferencias: string[];
}

type SessionStatus = "loading" | "ready" | "error";

const roles: Record<string, string> = {
  ADMINISTRADOR: "Administrador",
  VENDEDOR: "Vendedor",
  CLIENTE: "Cliente"
};

let snapshot: { user: SessionUser | null; status: SessionStatus } = { user: null, status: "loading" };
let accessToken: string | null = null;
let accessTokenExpiresAt = 0;
let refreshInFlight: Promise<string | null> | null = null;
let restorationInFlight: Promise<void> | null = null;

export class SessionError extends Error {
  constructor(message: string, public status: number | null = null) {
    super(message);
    this.name = "SessionError";
  }
}

async function requestAuth(path: string, body?: unknown) {
  let response: Response;
  try {
    response = await fetch(`/api/auth/${path}`, {
      method: "POST",
      credentials: "include",
      cache: "no-store",
      headers: {
        Accept: "application/json",
        ...(body ? { "Content-Type": "application/json" } : {})
      },
      ...(body ? { body: JSON.stringify(body) } : {})
    });
  } catch (error) {
    if (error instanceof DOMException && error.name === "AbortError") throw error;
    throw new SessionError("No fue posible verificar la sesión con el backend.");
  }

  if (response.status === 204) return null;

  let data: { error?: string; message?: string } & Record<string, unknown>;
  try {
    data = await response.json();
  } catch {
    throw new SessionError("El backend devolvió una respuesta de autenticación inválida.", response.status);
  }
  if (!response.ok) {
    throw new SessionError(data.message || data.error || `La autenticación falló (${response.status}).`, response.status);
  }
  return data;
}

function mapUser(user: Record<string, unknown>): SessionUser {
  const tipo = roles[String(user.role)];
  const freeCakeYear = Number.isInteger(user.freeCakeYear) ? Number(user.freeCakeYear) : null;
  if (!tipo || typeof user.email !== "string" || typeof user.run !== "string") {
    throw new SessionError("El backend devolvió datos de usuario incompletos.");
  }
  return {
    run: user.run,
    nombre: String(user.firstName || ""),
    apellidos: String(user.lastName || ""),
    correo: user.email,
    fechaNacimiento: String(user.birthDate || ""),
    tipo,
    region: String(user.region || ""),
    comuna: String(user.commune || ""),
    direccion: String(user.address || ""),
    codigoPromo: String(user.promoCode || ""),
    tortaGratisAnio: freeCakeYear,
    telefono: "",
    preferencias: []
  };
}

function applySession(data: Record<string, unknown>) {
  if (typeof data.accessToken !== "string" || !data.accessToken ||
      typeof data.expiresIn !== "number" || data.expiresIn <= 0 ||
      !data.user || typeof data.user !== "object") {
    throw new SessionError("El backend devolvió una sesión inválida.");
  }
  const user = mapUser(data.user as Record<string, unknown>);
  accessToken = data.accessToken;
  accessTokenExpiresAt = Date.now() + data.expiresIn * 1000;
  snapshot = { user, status: "ready" };
  notificar();
  return user;
}

function clearSession(status: SessionStatus = "ready") {
  accessToken = null;
  accessTokenExpiresAt = 0;
  snapshot = { user: null, status };
  notificar();
}

export const SesionAuth = {
  actual: () => snapshot.user,
  estado: () => snapshot.status,

  establecerLocal(usuario: Record<string, unknown>) {
    const freeCakeYear = Number.isInteger(usuario.tortaGratisAnio) ? Number(usuario.tortaGratisAnio) : null;
    const user = {
      run: String(usuario.run || ""),
      nombre: String(usuario.nombre || ""),
      apellidos: String(usuario.apellidos || ""),
      correo: String(usuario.correo || ""),
      fechaNacimiento: String(usuario.fechaNacimiento || ""),
      tipo: String(usuario.tipo || ""),
      region: String(usuario.region || ""),
      comuna: String(usuario.comuna || ""),
      direccion: String(usuario.direccion || ""),
      codigoPromo: String(usuario.codigoPromo || ""),
      tortaGratisAnio: freeCakeYear,
      telefono: String(usuario.telefono || ""),
      preferencias: Array.isArray(usuario.preferencias) ? usuario.preferencias : []
    };
    snapshot = { user, status: "ready" };
    notificar();
    return user;
  },

  async iniciarSesion(email: string, password: string) {
    const data = await requestAuth("login", { email, password });
    return applySession(data);
  },

  async registrar(datos: Record<string, unknown>) {
    const data = await requestAuth("register", {
      run: datos.run,
      firstName: datos.nombre,
      lastName: datos.apellidos,
      email: datos.correo,
      password: datos.password,
      birthDate: datos.fechaNacimiento || null,
      region: datos.region,
      commune: datos.comuna,
      address: datos.direccion,
      promoCode: datos.codigoPromo || ""
    });
    return applySession(data);
  },

  async renovar() {
    if (refreshInFlight) return refreshInFlight;
    refreshInFlight = requestAuth("refresh")
      .then(data => data ? accessTokenAfterApply(data) : null)
      .catch(error => {
        if (error instanceof SessionError && error.status === 401) {
          clearSession();
          return null;
        }
        snapshot = { ...snapshot, status: "error" };
        notificar();
        throw error;
      })
      .finally(() => { refreshInFlight = null; });
    return refreshInFlight;
  },

  async restaurar() {
    if (restorationInFlight) return restorationInFlight;
    snapshot = { ...snapshot, status: "loading" };
    notificar();
    restorationInFlight = this.renovar()
      .then(() => undefined)
      .catch(() => undefined)
      .finally(() => { restorationInFlight = null; });
    return restorationInFlight;
  },

  async tokenParaSolicitud() {
    if (!accessToken) return null;
    if (accessTokenExpiresAt - Date.now() <= 30_000) return this.renovar();
    return accessToken;
  },

  async cerrar() {
    clearSession();
    try {
      await requestAuth("logout");
    } catch (error) {
      snapshot = { user: null, status: "error" };
      notificar();
      throw error;
    }
  },

  reiniciarParaPruebas() {
    clearSession();
  }
};

function accessTokenAfterApply(data: Record<string, unknown>) {
  applySession(data);
  return accessToken;
}
