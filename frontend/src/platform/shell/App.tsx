import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactNode } from "react";
import { CognitoAuthProvider, useCognitoAuth } from "../auth/CognitoAuthContext";
import { PersonaProvider } from "../auth/PersonaContext";
import { personaFromSession } from "../auth/cognitoSession";
import { TenantProvider } from "../auth/TenantContext";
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
  if (!auth.enabled) {
    return children;
  }
  if (!auth.ready) {
    return <p className="p-8 text-sm">Checking Cognito session…</p>;
  }
  if (!auth.session) {
    return (
      <main className="mx-auto flex min-h-screen w-full min-w-0 max-w-lg flex-col justify-center gap-4 p-6 sm:p-8">
        <h1 className="text-2xl font-semibold">Wire Desk</h1>
        <p className="text-sm text-[#314556]">
          Sign in to reach the hosted API. Demo operators: alice, bob, carol, dave, or eve (password from Terraform).
          Google SSO uses your company/personal Google account; role comes from IdP mapping, not a self-serve picker.
        </p>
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
          Sign in with Cognito
        </button>
      </main>
    );
  }
  if (!personaFromSession(auth.session)) {
    return (
      <main className="mx-auto flex min-h-screen w-full min-w-0 max-w-lg flex-col justify-center gap-4 p-6 sm:p-8">
        <h1 className="text-2xl font-semibold">Wire Desk</h1>
        <p className="border border-stamp/40 bg-[#F8E8E4] px-3 py-2 text-sm text-stamp" role="alert">
          Signed in as {auth.session.username}, but this Cognito user has no role_* group. Sign out and use a
          persona user (alice…eve) or desk-operator.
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
              <AuthGate>
                <DeskShell />
              </AuthGate>
            </TenantProvider>
          </PersonaProvider>
        </FlagProvider>
      </CognitoAuthProvider>
    </QueryClientProvider>
  );
}
