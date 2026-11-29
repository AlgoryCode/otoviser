import type { AuthResponse, User } from "./types";

const KEY = "otoviser-admin-session:" + __ENV_NAME__;

interface Session {
  accessToken: string;
  refreshToken: string;
  user: User;
}

export class ApiError extends Error {
  constructor(public status: number, message: string, public code?: string) {
    super(message);
  }
}

let session: Session | null = load();
const listeners = new Set<() => void>();

function load(): Session | null {
  try {
    const raw = localStorage.getItem(KEY);
    return raw ? (JSON.parse(raw) as Session) : null;
  } catch {
    return null;
  }
}

function save(next: Session | null) {
  session = next;
  try {
    if (next) localStorage.setItem(KEY, JSON.stringify(next));
    else localStorage.removeItem(KEY);
  } catch {
    // Private mode: the session lives only in memory.
  }
  listeners.forEach((l) => l());
}

export function currentUser(): User | null {
  return session?.user ?? null;
}

export function onSessionChange(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

async function readError(res: Response): Promise<ApiError> {
  try {
    const body = await res.json();
    const field = body.errors?.[0]?.message;
    return new ApiError(res.status, field ?? body.message ?? `Hata ${res.status}`, body.code);
  } catch {
    return new ApiError(res.status, res.status === 502 || res.status === 504
      ? "Sunucuya ulaşılamadı. Backend çalışıyor mu?"
      : `Hata ${res.status}`);
  }
}

export async function login(email: string, password: string): Promise<void> {
  const res = await fetch("/api/v1/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password }),
  });
  if (!res.ok) throw await readError(res);
  const auth = (await res.json()) as AuthResponse;
  if (auth.user.role !== "PLATFORM_ADMIN") {
    // Do not keep a session that cannot use the panel.
    void fetch("/api/v1/auth/logout", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken: auth.refreshToken }),
    });
    throw new ApiError(403, "Bu hesap yönetim paneline giremez.");
  }
  save({ accessToken: auth.accessToken, refreshToken: auth.refreshToken, user: auth.user });
}

export async function logout(): Promise<void> {
  const refreshToken = session?.refreshToken;
  save(null);
  if (refreshToken) {
    await fetch("/api/v1/auth/logout", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ refreshToken }),
    }).catch(() => undefined);
  }
}

let refreshing: Promise<boolean> | null = null;

async function refresh(): Promise<boolean> {
  if (!session) return false;
  refreshing ??= (async () => {
    try {
      const res = await fetch("/api/v1/auth/refresh", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ refreshToken: session!.refreshToken }),
      });
      if (!res.ok) {
        save(null);
        return false;
      }
      const auth = (await res.json()) as AuthResponse;
      save({ accessToken: auth.accessToken, refreshToken: auth.refreshToken, user: auth.user });
      return true;
    } finally {
      refreshing = null;
    }
  })();
  return refreshing;
}

/** Sends the request with the access token, renewing it once on 401. */
async function send(path: string, init: RequestInit = {}): Promise<Response> {
  const attempt = () =>
    fetch(path, {
      ...init,
      headers: { ...(init.headers ?? {}), ...(session ? { Authorization: `Bearer ${session.accessToken}` } : {}) },
    });
  let res = await attempt();
  if (res.status === 401 && (await refresh())) {
    res = await attempt();
  }
  if (res.status === 401) save(null);
  if (!res.ok) throw await readError(res);
  return res;
}

export async function api<T>(path: string, method = "GET", body?: unknown): Promise<T> {
  const res = await send("/api/v1" + path, {
    method,
    headers: body !== undefined ? { "Content-Type": "application/json" } : undefined,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  return res.status === 204 ? (undefined as T) : ((await res.json()) as T);
}

/** A protected file (document, photo) as an object URL; the caller revokes it. */
export async function fileUrl(path: string): Promise<{ url: string; type: string }> {
  const res = await send("/api/v1" + path);
  const blob = await res.blob();
  return { url: URL.createObjectURL(blob), type: blob.type };
}

export const ENV_NAME = __ENV_NAME__;
export const API_TARGET = __API_TARGET__;
