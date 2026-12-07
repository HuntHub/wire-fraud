import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { useEffect, useState, type ReactNode } from "react";
import { CognitoAuthProvider, useCognitoAuth } from "../auth/CognitoAuthContext";
import { PersonaProvider } from "../auth/PersonaContext";
import {
  clearPendingInvite,
  personaFromSession,
  readPendingInvite,
  redeemDeskInvite,
  refreshSessionTokens,
} from "../auth/cognitoSession";
import { TenantProvider } from "../auth/TenantContext";
import { FlashProvider } from "../feedback/FlashContext";
import { FlagProvider } from "../flags/FlagContext";
import { DeskShell } from "./DeskShell";

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
    },
  },
});

function AuthGate({ children }: { children: ReactNode }) {
  const auth = useCognitoAuth();
  const [inviteError, setInviteError] = useState<string | null>(null);
  const [redeeming, setRedeeming] = useState(false);
  const pendingInvite = typeof window !== "undefined" ? readPendingInvite() : null;
  const hasPersona = Boolean(auth.session && personaFromSession(auth.session));

  useEffect(() => {
    if (!auth.ready || !auth.session || hasPersona || !pendingInvite) {
      return;
    }
    let cancelled = false;
    setRedeeming(true);
    setInviteError(null);
    void (async () => {
      try {
        await redeemDeskInvite(auth.session!.accessToken, pendingInvite);
        if (cancelled) {
          return;
        }
        clearPendingInvite();
        await refreshSessionTokens(auth.session!);
        if (!cancelled) {
          window.location.assign(window.location.pathname);
        }
      } catch (err) {
        if (!cancelled) {
          setInviteError(err instanceof Error ? err.message : "Could not finish signing in.");
          setRedeeming(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [auth.ready, auth.session, hasPersona, pendingInvite]);

  if (!auth.enabled) {
    return children;
  }
  if (!auth.ready) {
    return <p className="p-8 text-sm">Signing you in…</p>;
  }
  if (!auth.session) {
    return (
      <main className="mx-auto flex min-h-screen w-full min-w-0 max-w-lg flex-col justify-center gap-4 p-6 sm:p-8">
        <h1 className="text-2xl font-semibold">Wire Desk</h1>
        <p className="text-sm text-[#314556]">
          Sign in to review and approve outgoing wires. If you were invited, use the same email that
          received the invite.
        </p>
        {pendingInvite && (
          <p className="border border-line bg-white px-3 py-2 text-sm text-[#314556]">
            Your invite is ready — continue below to join the desk.
          </p>
        )}
        {auth.error && (
          <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
            {auth.error}
          </p>
        )}
        {auth.googleSsoEnabled && (
          <button
            type="button"
            className="rounded-sm bg-fed px-4 py-2 text-sm font-semibold text-white"
            onClick={() => void auth.loginWithGoogle()}
          >
            Continue with Google
          </button>
        )}
        <button
          type="button"
          className={`rounded-sm px-4 py-2 text-sm font-semibold ${
            auth.googleSsoEnabled ? "bg-white text-ink ring-1 ring-line" : "bg-fed text-white"
          }`}
          onClick={() => void auth.login()}
        >
          Sign in
        </button>
      </main>
    );
  }
  if (!hasPersona) {
    if (redeeming || (pendingInvite && !inviteError)) {
      return <p className="p-8 text-sm">Finishing setup…</p>;
    }
    return (
      <main className="mx-auto flex min-h-screen w-full min-w-0 max-w-lg flex-col justify-center gap-4 p-6 sm:p-8">
        <h1 className="text-2xl font-semibold">Wire Desk</h1>
        <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          {inviteError
            ? inviteError
            : "This account is not on the desk yet. Ask an administrator for an invite, then sign in again."}
        </p>
        <button
          type="button"
          className="rounded-sm bg-fed px-4 py-2 text-sm font-semibold text-white"
          onClick={() => auth.logout()}
        >
          Sign out
        </button>
      </main>
    );
  }
  return children;
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <CognitoAuthProvider>
        <FlagProvider>
          <PersonaProvider>
            <TenantProvider>
              <FlashProvider>
                <AuthGate>
                  <DeskShell />
                </AuthGate>
              </FlashProvider>
            </TenantProvider>
          </PersonaProvider>
        </FlagProvider>
      </CognitoAuthProvider>
    </QueryClientProvider>
  );
}
