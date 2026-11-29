import { createContext, useContext, useState, type ReactNode } from "react";
import { PERSONAS, type Persona } from "../../shared/domain/types";

type PersonaContextValue = {
  persona: Persona;
  setPersona: (persona: Persona) => void;
};

const PersonaContext = createContext<PersonaContextValue | null>(null);

export function PersonaProvider({ children }: { children: ReactNode }) {
  const [persona, setPersona] = useState<Persona>(PERSONAS[0]);
  return <PersonaContext.Provider value={{ persona, setPersona }}>{children}</PersonaContext.Provider>;
}

export function usePersona(): PersonaContextValue {
  const context = useContext(PersonaContext);
  if (!context) {
    throw new Error("usePersona must be used inside PersonaProvider.");
  }
  return context;
}
