import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { PERSONAS, type Persona } from "../../shared/domain/types";
import { useCognitoAuth } from "./CognitoAuthContext";
import { personaFromSession } from "./cognitoSession";

type PersonaContextValue = {
  persona: Persona;
  setPersona: (persona: Persona) => void;
  /** When Cognito is signed in, actor is token-bound and the desk switcher is hidden. */
  lockedToSession: boolean;
};

const PersonaContext = createContext<PersonaContextValue | null>(null);

export function PersonaProvider({ children }: { children: ReactNode }) {
  const cognito = useCognitoAuth();
  const sessionPersona = personaFromSession(cognito.session);
  const lockedToSession = cognito.enabled && cognito.session != null && sessionPersona != null;
  const [persona, setPersonaState] = useState<Persona>(sessionPersona ?? PERSONAS[0]);
  const sessionActorKey = sessionPersona ? `${sessionPersona.userId}:${sessionPersona.role}` : "";

  useEffect(() => {
    if (!sessionActorKey || !cognito.session) {
      return;
    }
    const next = personaFromSession(cognito.session);
    if (!next) {
      return;
    }
    setPersonaState((current) =>
      current.userId === next.userId && current.role === next.role ? current : next,
    );
  }, [sessionActorKey, cognito.session]);

  function setPersona(next: Persona) {
    if (lockedToSession) {
      return;
    }
    setPersonaState(next);
  }

  return (
    <PersonaContext.Provider value={{ persona, setPersona, lockedToSession }}>
      {children}
    </PersonaContext.Provider>
  );
}

export function usePersona(): PersonaContextValue {
  const context = useContext(PersonaContext);
  if (!context) {
    throw new Error("usePersona must be used inside PersonaProvider.");
  }
  return context;
}
