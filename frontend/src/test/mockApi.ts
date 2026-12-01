import { vi } from "vitest";

export const CSRF_URL = "/api/auth/csrf";

type Reply = () => Response | Promise<Response>;

export function stubApi(...replies: Reply[]) {
  let next = 0;
  const fetchMock = vi.fn(async (url: string) => {
    if (url === CSRF_URL) {
      return Response.json({ headerName: "X-XSRF-TOKEN", token: "tok" });
    }
    const reply = replies[Math.min(next, replies.length - 1)];
    next += 1;
    return reply();
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

export function apiCalls(fetchMock: ReturnType<typeof stubApi>): [string, RequestInit][] {
  return (fetchMock.mock.calls as unknown as [string, RequestInit][]).filter(([url]) => url !== CSRF_URL);
}
