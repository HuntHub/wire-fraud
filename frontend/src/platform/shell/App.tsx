import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { PersonaProvider } from "../auth/PersonaContext";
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

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <FlagProvider>
        <PersonaProvider>
          <DeskShell />
        </PersonaProvider>
      </FlagProvider>
    </QueryClientProvider>
  );
}
