import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import {
  beginHostedUiLogin,
  captureInviteFromUrl,
  clearSession,
  completeHostedUiLoginIfPresent,
  isCognitoEnabled,
  isGoogleSsoEnabled,
  logoutHostedUi,
  readSession,
  type CognitoSession,
} from "./cognitoSession";

type CognitoAuthValue = {
  enabled: boolean;
  googleSsoEnabled: boolean;
  ready: boolean;
  session: CognitoSession | null;
  error: string | null;
  login: () => Promise<void>;
  loginWithGoogle: () => Promise<void>;
  logout: () => void;
};

const CognitoAuthContext = createContext<CognitoAuthValue | null>(null);

export function CognitoAuthProvider({ children }: { children: ReactNode }) {
  const enabled = isCognitoEnabled();
  const [ready, setReady] = useState(!enabled);
  const [session, setSession] = useState<CognitoSession | null>(() => (enabled ? readSession() : null));
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!enabled) return;
    captureInviteFromUrl();
    let cancelled = false;
    void (async () => {
      try {
        const next = await completeHostedUiLoginIfPresent();
        if (!cancelled) {
          setSession(next);
          setError(null);
        }
      } catch (err) {
        if (!cancelled) {
          clearSession();
          setSession(null);
          setError(err instanceof Error ? err.message : "Cognito login failed.");
        }
      } finally {
        if (!cancelled) setReady(true);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [enabled]);

  const value: CognitoAuthValue = {
    enabled,
    googleSsoEnabled: enabled && isGoogleSsoEnabled(),
    ready,
    session,
    error,
    login: () => beginHostedUiLogin(),
    loginWithGoogle: () => beginHostedUiLogin({ identityProvider: "Google" }),
    logout: logoutHostedUi,
  };

  return <CognitoAuthContext.Provider value={value}>{children}</CognitoAuthContext.Provider>;
}

export function useCognitoAuth(): CognitoAuthValue {
  const context = useContext(CognitoAuthContext);
  if (!context) {
    throw new Error("useCognitoAuth must be used inside CognitoAuthProvider.");
  }
  return context;
}
