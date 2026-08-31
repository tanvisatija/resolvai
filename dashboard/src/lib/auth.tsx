"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { useRouter, usePathname } from "next/navigation";
import { apiFetch, configureApiAuth } from "./api";
import type { AuthResponse, User, UserRole } from "./types";
import { normalizeRole } from "./types";

function normalizeAuthUser(user: AuthResponse["user"]): User {
  return { ...user, role: normalizeRole(user.role as string) };
}

interface AuthContextValue {
  user: User | null;
  isLoading: boolean;
  isAuthenticated: boolean;
  login: (email: string, password: string) => Promise<void>;
  register: (data: RegisterData) => Promise<void>;
  logout: () => Promise<void>;
  refresh: () => Promise<boolean>;
  getAccessToken: () => string | null;
}

interface RegisterData {
  email: string;
  password: string;
  firstName: string;
  lastName: string;
  organizationName: string;
}

const AuthContext = createContext<AuthContextValue | null>(null);

const PUBLIC_PATHS = ["/", "/sign-in", "/register", "/forgot-password"];

function isPublicPath(path: string): boolean {
  return PUBLIC_PATHS.some((p) => path === p || path.startsWith(`${p}/`));
}

function homeForRole(role: UserRole): string {
  switch (role) {
    case "CUSTOMER":
      return "/portal";
    case "ENGINEER":
      return "/engineer";
    case "MANAGER":
      return "/manager";
    case "ADMIN":
      return "/admin/users";
    default:
      return "/portal";
  }
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const accessTokenRef = useRef<string | null>(null);
  const expiresAtRef = useRef<number | null>(null);
  const router = useRouter();
  const pathname = usePathname();

  const getAccessToken = useCallback(() => accessTokenRef.current, []);

  const setToken = useCallback((token: string, expiresIn: number) => {
    accessTokenRef.current = token;
    expiresAtRef.current = Date.now() + expiresIn * 1000;
  }, []);

  const clearToken = useCallback(() => {
    accessTokenRef.current = null;
    expiresAtRef.current = null;
    setUser(null);
  }, []);

  const refreshToken = useCallback(async (): Promise<string | null> => {
    try {
      const data = await apiFetch<AuthResponse>("/auth/refresh", {
        method: "POST",
        skipAuth: true,
      });
      setToken(data.accessToken, data.expiresIn);
      setUser(normalizeAuthUser(data.user));
      return data.accessToken;
    } catch {
      clearToken();
      return null;
    }
  }, [setToken, clearToken]);

  const refresh = useCallback(async (): Promise<boolean> => {
    const token = await refreshToken();
    return token !== null;
  }, [refreshToken]);

  useEffect(() => {
    configureApiAuth(getAccessToken, refreshToken);
  }, [getAccessToken, refreshToken]);

  useEffect(() => {
    let cancelled = false;

    async function init() {
      if (isPublicPath(pathname)) {
        try {
          await refresh();
        } catch {
          /* no session */
        }
        if (!cancelled) setIsLoading(false);
        return;
      }

      const ok = await refresh();
      if (!cancelled) {
        if (!ok) {
          router.replace(`/sign-in?redirect=${encodeURIComponent(pathname)}`);
        }
        setIsLoading(false);
      }
    }

    init();
    return () => {
      cancelled = true;
    };
  }, [pathname, refresh, router]);

  const login = useCallback(
    async (email: string, password: string) => {
      const data = await apiFetch<AuthResponse>("/auth/login", {
        method: "POST",
        body: { email, password },
        skipAuth: true,
      });
      setToken(data.accessToken, data.expiresIn);
      const user = normalizeAuthUser(data.user);
      setUser(user);
      router.push(homeForRole(user.role));
    },
    [setToken, router]
  );

  const register = useCallback(
    async (data: RegisterData) => {
      await apiFetch("/auth/register", {
        method: "POST",
        body: data,
        skipAuth: true,
      });
      await login(data.email, data.password);
    },
    [login]
  );

  const logout = useCallback(async () => {
    try {
      await apiFetch("/auth/logout", { method: "POST" });
    } catch {
      /* ignore */
    }
    clearToken();
    router.push("/sign-in");
  }, [clearToken, router]);

  const value = useMemo(
    () => ({
      user,
      isLoading,
      isAuthenticated: !!user,
      login,
      register,
      logout,
      refresh,
      getAccessToken,
    }),
    [user, isLoading, login, register, logout, refresh, getAccessToken]
  );

  return (
    <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used within AuthProvider");
  return ctx;
}

export function useRequireRole(roles: UserRole[]) {
  const { user, isLoading } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (isLoading) return;
    if (!user) {
      router.replace("/sign-in");
      return;
    }
    if (!roles.includes(user.role)) {
      router.replace(homeForRole(user.role));
    }
  }, [user, isLoading, roles, router]);

  return { user, isLoading, allowed: user ? roles.includes(user.role) : false };
}

export { homeForRole };
