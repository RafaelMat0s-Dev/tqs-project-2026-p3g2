import { createContext, type ReactNode, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { currentStaff, signIn, signOut, type StaffAccount } from "../api/staff";

type SessionState =
  { status: "loading" } | { status: "anonymous" } | { status: "signed-in"; account: StaffAccount };

interface StaffSessionValue {
  session: SessionState;
  login: (email: string, password: string) => Promise<StaffAccount>;
  logout: () => Promise<void>;
}

const StaffSessionContext = createContext<StaffSessionValue | undefined>(undefined);

export function StaffSessionProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<SessionState>({ status: "loading" });

  useEffect(() => {
    let active = true;
    void currentStaff().then((account) => {
      if (active) {
        setSession(account ? { status: "signed-in", account } : { status: "anonymous" });
      }
    });
    return () => {
      active = false;
    };
  }, []);

  const login = useCallback(async (email: string, password: string) => {
    const account = await signIn(email, password);
    setSession({ status: "signed-in", account });
    return account;
  }, []);

  const logout = useCallback(async () => {
    await signOut().catch(() => undefined);
    setSession({ status: "anonymous" });
  }, []);

  const value = useMemo(() => ({ session, login, logout }), [session, login, logout]);
  return <StaffSessionContext.Provider value={value}>{children}</StaffSessionContext.Provider>;
}

export function useStaffSession(): StaffSessionValue {
  const value = useContext(StaffSessionContext);
  if (value === undefined) {
    throw new Error("useStaffSession tem de estar dentro de StaffSessionProvider");
  }
  return value;
}
