import { createContext, useCallback, useContext, useEffect, useRef, useState, type ReactNode } from "react";
import { FlashBanner } from "../../shared/ui/FlashBanner";

type FlashTone = "success" | "error";

type FlashState = {
  tone: FlashTone;
  message: string;
  id: number;
};

type FlashApi = {
  success: (message: string) => void;
  error: (message: string) => void;
  clear: () => void;
};

const FlashContext = createContext<FlashApi | null>(null);

const AUTO_DISMISS_MS = 4_500;

export function FlashProvider({ children }: { children: ReactNode }) {
  const [flash, setFlash] = useState<FlashState | null>(null);
  const timerRef = useRef<number | null>(null);
  const nextId = useRef(0);

  const clear = useCallback(() => {
    if (timerRef.current != null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
    setFlash(null);
  }, []);

  const show = useCallback(
    (tone: FlashTone, message: string) => {
      if (timerRef.current != null) {
        window.clearTimeout(timerRef.current);
      }
      nextId.current += 1;
      setFlash({ tone, message, id: nextId.current });
      timerRef.current = window.setTimeout(() => {
        setFlash(null);
        timerRef.current = null;
      }, AUTO_DISMISS_MS);
    },
    [],
  );

  useEffect(() => {
    return () => {
      if (timerRef.current != null) {
        window.clearTimeout(timerRef.current);
      }
    };
  }, []);

  const api: FlashApi = {
    success: (message) => show("success", message),
    error: (message) => show("error", message),
    clear,
  };

  return (
    <FlashContext.Provider value={api}>
      {flash && (
        <div className="pointer-events-none fixed inset-x-0 top-0 z-50 flex justify-center p-3 sm:p-4">
          <div className="pointer-events-auto w-full max-w-lg shadow-slip">
            <FlashBanner tone={flash.tone} message={flash.message} onDismiss={clear} />
          </div>
        </div>
      )}
      {children}
    </FlashContext.Provider>
  );
}

export function useFlash(): FlashApi {
  const context = useContext(FlashContext);
  if (!context) {
    throw new Error("useFlash must be used inside FlashProvider.");
  }
  return context;
}
