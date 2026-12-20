import { apiFetch, type ApiResult } from "../../api/client";

export type RegisteredUser = { id: number; email: string };

// Creates the account only: the response sets no cookie and carries no token.
export function register(email: string, password: string): Promise<ApiResult<RegisteredUser>> {
  return apiFetch<RegisteredUser>("/api/auth/register", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password }),
  });
}
