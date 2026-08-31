import type { ApiError } from "./types";

export const API_URL =
  process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080/api/v1";

export class ApiRequestError extends Error {
  constructor(
    public status: number,
    public code: string,
    message: string,
    public fieldErrors?: ApiError["fieldErrors"],
    public details?: Record<string, unknown>
  ) {
    super(message);
    this.name = "ApiRequestError";
  }
}

type TokenGetter = () => string | null;
type TokenRefresher = () => Promise<string | null>;

let getAccessToken: TokenGetter = () => null;
let refreshAccessToken: TokenRefresher = async () => null;

export function configureApiAuth(
  getter: TokenGetter,
  refresher: TokenRefresher
) {
  getAccessToken = getter;
  refreshAccessToken = refresher;
}

export interface FetchOptions extends Omit<RequestInit, "body"> {
  body?: unknown;
  skipAuth?: boolean;
}

let refreshPromise: Promise<string | null> | null = null;

async function doRefresh(): Promise<string | null> {
  if (!refreshPromise) {
    refreshPromise = refreshAccessToken().finally(() => {
      refreshPromise = null;
    });
  }
  return refreshPromise;
}

export async function apiFetch<T>(
  path: string,
  options: FetchOptions = {}
): Promise<T> {
  const { body, skipAuth, headers: customHeaders, ...rest } = options;

  const headers: Record<string, string> = {
    Accept: "application/json",
    ...(customHeaders as Record<string, string>),
  };

  if (body !== undefined && !(body instanceof FormData)) {
    headers["Content-Type"] = "application/json";
  }

  if (!skipAuth) {
    const token = getAccessToken();
    if (token) {
      headers["Authorization"] = `Bearer ${token}`;
    }
  }

  const url = path.startsWith("http") ? path : `${API_URL}${path}`;

  const response = await fetch(url, {
    ...rest,
    credentials: "include",
    headers,
    body:
      body instanceof FormData
        ? body
        : body !== undefined
          ? JSON.stringify(body)
          : undefined,
  });

  if (response.status === 401 && !skipAuth) {
    const newToken = await doRefresh();
    if (newToken) {
      headers["Authorization"] = `Bearer ${newToken}`;
      const retry = await fetch(url, {
        ...rest,
        credentials: "include",
        headers,
        body:
          body instanceof FormData
            ? body
            : body !== undefined
              ? JSON.stringify(body)
              : undefined,
      });
      return parseResponse<T>(retry);
    }
  }

  return parseResponse<T>(response);
}

/**
 * Fetches a binary response (file downloads) using the same auth and refresh path as
 * {@link apiFetch}. A plain `<a href>` cannot carry the bearer token, so downloads come through
 * here and are handed to the browser as a blob.
 */
export async function apiFetchBlob(
  path: string
): Promise<{ blob: Blob; fileName?: string }> {
  const url = path.startsWith("http") ? path : `${API_URL}${path}`;

  const request = (token: string | null) =>
    fetch(url, {
      credentials: "include",
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });

  let response = await request(getAccessToken());
  if (response.status === 401) {
    const refreshed = await doRefresh();
    if (refreshed) {
      response = await request(refreshed);
    }
  }

  if (!response.ok) {
    const text = await response.text().catch(() => "");
    let code = "DOWNLOAD_FAILED";
    let message = response.statusText;
    try {
      const parsed = text ? (JSON.parse(text) as ApiError) : null;
      code = parsed?.code ?? code;
      message = parsed?.message ?? message;
    } catch {
      // Body was not JSON; the status text is the best message available.
    }
    throw new ApiRequestError(response.status, code, message);
  }

  return {
    blob: await response.blob(),
    fileName: parseFileName(response.headers.get("Content-Disposition")),
  };
}

/** Pulls the filename out of a Content-Disposition header, preferring the RFC 5987 form. */
function parseFileName(header: string | null): string | undefined {
  if (!header) return undefined;
  const encoded = /filename\*=UTF-8''([^;]+)/i.exec(header);
  if (encoded) {
    try {
      return decodeURIComponent(encoded[1]);
    } catch {
      // Fall through to the plain filename below.
    }
  }
  const plain = /filename="?([^";]+)"?/i.exec(header);
  return plain ? plain[1] : undefined;
}

/** Hands a fetched blob to the browser as a download. */
export function saveBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = fileName;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

async function parseResponse<T>(response: Response): Promise<T> {
  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  const data = text ? JSON.parse(text) : null;

  if (!response.ok) {
    const err = data as ApiError | null;
    throw new ApiRequestError(
      response.status,
      err?.code ?? "UNKNOWN_ERROR",
      err?.message ?? response.statusText,
      err?.fieldErrors,
      err?.details
    );
  }

  return data as T;
}

export function buildQuery(params: Record<string, string | number | boolean | undefined | null>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== "") {
      search.set(key, String(value));
    }
  }
  const qs = search.toString();
  return qs ? `?${qs}` : "";
}
