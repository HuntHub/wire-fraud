const STORAGE_PREFIX = "wire-desk-cognito:";

export type CognitoConfig = {
  domain: string;
  clientId: string;
  redirectUri: string;
};

export type CognitoSession = {
  accessToken: string;
  idToken: string;
  expiresAt: number;
  username: string;
};

function configured(): CognitoConfig | null {
  const domain = import.meta.env.VITE_COGNITO_DOMAIN?.replace(/\/$/, "");
  const clientId = import.meta.env.VITE_COGNITO_CLIENT_ID;
  if (!domain || !clientId) {
    return null;
  }
  const redirectUri = import.meta.env.VITE_COGNITO_REDIRECT_URI ?? `${window.location.origin}/`;
  return { domain, clientId, redirectUri };
}

export function isCognitoEnabled(): boolean {
  return configured() != null;
}

function storageKey(suffix: string): string {
  return `${STORAGE_PREFIX}${suffix}`;
}

function randomString(bytes = 32): string {
  const array = new Uint8Array(bytes);
  crypto.getRandomValues(array);
  return Array.from(array, (value) => value.toString(16).padStart(2, "0")).join("");
}

function base64Url(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let binary = "";
  bytes.forEach((b) => {
    binary += String.fromCharCode(b);
  });
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function pkceChallenge(verifier: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(verifier));
  return base64Url(digest);
}

export function readSession(): CognitoSession | null {
  const raw = sessionStorage.getItem(storageKey("session"));
  if (!raw) return null;
  try {
    const session = JSON.parse(raw) as CognitoSession;
    if (!session.accessToken || session.expiresAt <= Date.now()) {
      clearSession();
      return null;
    }
    return session;
  } catch {
    clearSession();
    return null;
  }
}

export function clearSession(): void {
  sessionStorage.removeItem(storageKey("session"));
  sessionStorage.removeItem(storageKey("pkce"));
  sessionStorage.removeItem(storageKey("state"));
}

export async function beginHostedUiLogin(): Promise<void> {
  const config = configured();
  if (!config) {
    throw new Error("Cognito is not configured.");
  }
  const verifier = randomString(64);
  const state = randomString(16);
  const challenge = await pkceChallenge(verifier);
  sessionStorage.setItem(storageKey("pkce"), verifier);
  sessionStorage.setItem(storageKey("state"), state);
  const url = new URL(`https://${config.domain}/oauth2/authorize`);
  url.searchParams.set("client_id", config.clientId);
  url.searchParams.set("response_type", "code");
  url.searchParams.set("scope", "openid email profile");
  url.searchParams.set("redirect_uri", config.redirectUri);
  url.searchParams.set("state", state);
  url.searchParams.set("code_challenge_method", "S256");
  url.searchParams.set("code_challenge", challenge);
  window.location.assign(url.toString());
}

export async function completeHostedUiLoginIfPresent(): Promise<CognitoSession | null> {
  const config = configured();
  if (!config) return null;
  const params = new URLSearchParams(window.location.search);
  const code = params.get("code");
  const state = params.get("state");
  if (!code) return readSession();
  const expectedState = sessionStorage.getItem(storageKey("state"));
  const verifier = sessionStorage.getItem(storageKey("pkce"));
  if (!expectedState || state !== expectedState || !verifier) {
    clearSession();
    throw new Error("Cognito login state mismatch.");
  }
  const body = new URLSearchParams({
    grant_type: "authorization_code",
    client_id: config.clientId,
    code,
    redirect_uri: config.redirectUri,
    code_verifier: verifier,
  });
  const response = await fetch(`https://${config.domain}/oauth2/token`, {
    method: "POST",
    headers: { "content-type": "application/x-www-form-urlencoded" },
    body,
  });
  if (!response.ok) {
    clearSession();
    throw new Error(`Cognito token exchange failed (${response.status}).`);
  }
  const json = (await response.json()) as {
    access_token: string;
    id_token: string;
    expires_in: number;
  };
  const username = usernameFromJwt(json.id_token) ?? usernameFromJwt(json.access_token) ?? "operator";
  const session: CognitoSession = {
    accessToken: json.access_token,
    idToken: json.id_token,
    expiresAt: Date.now() + json.expires_in * 1000 - 30_000,
    username,
  };
  sessionStorage.setItem(storageKey("session"), JSON.stringify(session));
  sessionStorage.removeItem(storageKey("pkce"));
  sessionStorage.removeItem(storageKey("state"));
  window.history.replaceState({}, document.title, window.location.pathname);
  return session;
}

export function logoutHostedUi(): void {
  const config = configured();
  clearSession();
  if (!config) return;
  const url = new URL(`https://${config.domain}/logout`);
  url.searchParams.set("client_id", config.clientId);
  url.searchParams.set("logout_uri", config.redirectUri);
  window.location.assign(url.toString());
}

function usernameFromJwt(token: string): string | null {
  try {
    const payload = decodeJwtPayload(token);
    if (!payload) return null;
    return payload["cognito:username"] ?? payload.username ?? payload.email ?? null;
  } catch {
    return null;
  }
}

type JwtPayload = {
  username?: string;
  email?: string;
  "cognito:username"?: string;
  "cognito:groups"?: string[];
};

function decodeJwtPayload(token: string): JwtPayload | null {
  try {
    const part = token.split(".")[1];
    if (!part) return null;
    return JSON.parse(atob(part.replace(/-/g, "+").replace(/_/g, "/"))) as JwtPayload;
  } catch {
    return null;
  }
}

/** Tenant ids from Cognito group names {@code tenant_<id>} on access/id token. */
export function allowedTenantsFromSession(session: CognitoSession | null): string[] | null {
  if (!session) return null;
  const groups = [
    ...(decodeJwtPayload(session.accessToken)?.["cognito:groups"] ?? []),
    ...(decodeJwtPayload(session.idToken)?.["cognito:groups"] ?? []),
  ];
  const tenants = [
    ...new Set(
      groups
        .filter((group) => group.startsWith("tenant_"))
        .map((group) => group.slice("tenant_".length))
        .filter((id) => id.length > 0),
    ),
  ];
  return tenants.length > 0 ? tenants : null;
}
