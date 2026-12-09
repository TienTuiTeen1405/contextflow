import type { components } from "./generated/public";

export type ErrorCode = components["schemas"]["ErrorCode"];
export type ApiErrorBody = components["schemas"]["ApiError"];
type TransportError = Omit<ApiErrorBody, "code"> & { code: "HTTP_ERROR" };

export type QueryParamValue = string | number | boolean | null | undefined;
export type QueryParams = Record<string, QueryParamValue>;

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly body: ApiErrorBody | TransportError,
  ) {
    super(body.message);
    this.name = "ApiError";
  }
}

export function getCoreApiBaseUrl(): string {
  const configured =
    process.env.NEXT_PUBLIC_CORE_API_URL ?? "http://localhost:8080";
  return configured.replace(/\/+$/, "");
}

export function createIdempotencyKey(): string {
  return crypto.randomUUID();
}

export function buildQueryString(query?: QueryParams): string {
  if (!query) return "";
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null || value === "") continue;
    params.set(key, String(value));
  }
  const serialized = params.toString();
  return serialized ? `?${serialized}` : "";
}

export function isApiError(error: unknown): error is ApiError {
  return error instanceof ApiError;
}

export function hasApiErrorCode(
  error: unknown,
  code: ErrorCode | "HTTP_ERROR",
): boolean {
  return isApiError(error) && error.body.code === code;
}

const ERROR_MESSAGES: Partial<Record<ErrorCode | "HTTP_ERROR", string>> = {
  VALIDATION_ERROR: "Dữ liệu gửi lên chưa hợp lệ. Vui lòng kiểm tra lại.",
  INVALID_SSE_CURSOR: "Con trỏ đồng bộ sự kiện không hợp lệ.",
  UNAUTHENTICATED: "Phiên làm việc chưa được xác thực.",
  ACCOUNT_DISABLED: "Tài khoản hiện đang bị vô hiệu hóa.",
  FORBIDDEN: "Bạn không có quyền thực hiện thao tác này.",
  RESOURCE_NOT_FOUND: "Không tìm thấy tài nguyên được yêu cầu.",
  PROJECT_DELETING: "Dự án đang trong quá trình xóa và không thể thao tác.",
  CHAT_SCOPE_LOCKED: "Không gian hội thoại hiện đang bị khóa hoặc chỉ đọc.",
  IDEMPOTENCY_KEY_REUSED:
    "Khóa idempotency đã được dùng cho một nội dung khác.",
  CHAT_REQUEST_IN_PROGRESS:
    "Đang có yêu cầu AI đang xử lý trên tuyến này. Vui lòng đợi hoàn tất.",
  CONFLICT_STALE_REVISION:
    "Dữ liệu đã thay đổi trên máy chủ. Vui lòng tải lại trước khi lưu.",
  SOURCE_DELETED: "Nguồn tham chiếu đã bị xóa.",
  SSE_CURSOR_EXPIRED:
    "Luồng sự kiện đã hết hạn lưu trữ. Đang đồng bộ lại trạng thái mới nhất.",
  USER_CREDENTIAL_UNAVAILABLE:
    "Bạn chưa cấu hình API key hợp lệ để thực hiện chat.",
  DISCLOSURE_REQUIRED:
    "Cần xác nhận thông báo quyền riêng tư trước khi tiếp tục.",
  INVALID_EXPLICIT_REFERENCE:
    "Trích dẫn hoặc tham chiếu @Main không hợp lệ hoặc đã cũ.",
  EXPLICIT_REFERENCE_BUDGET_EXCEEDED:
    "Tổng dung lượng trích dẫn và tham chiếu vượt quá giới hạn cho phép.",
  STAGE_CONTEXT_LIMIT: "Mạch chính đã chạm giới hạn ngữ cảnh.",
  BRANCH_CONTEXT_LIMIT: "Nhánh phụ đã chạm giới hạn ngữ cảnh.",
  APP_USAGE_LIMIT_EXCEEDED:
    "Đã vượt hạn mức sử dụng token trong tháng hiện tại.",
  PROVIDER_RATE_LIMITED: "Nhà cung cấp AI đang giới hạn tần suất. Hãy thử lại.",
  PROVIDER_QUOTA_EXHAUSTED: "Hạn mức API key với nhà cung cấp AI đã hết.",
  PLATFORM_CREDENTIAL_UNAVAILABLE:
    "Khóa nền tảng hiện chưa sẵn sàng cho tác vụ này.",
  PROVIDER_UNAVAILABLE: "Dịch vụ AI tạm thời gián đoạn. Vui lòng thử lại sau.",
  WORKER_LEASE_EXPIRED: "Tác vụ xử lý bị gián đoạn quá thời gian chờ.",
  HTTP_ERROR: "Không thể kết nối tới máy chủ xử lý.",
};

export function getApiErrorMessage(error: unknown): string {
  if (isApiError(error)) {
    return (
      ERROR_MESSAGES[error.body.code] ??
      error.body.message ??
      "Không thể xử lý yêu cầu."
    );
  }
  if (error instanceof Error && error.message) {
    return error.message;
  }
  return "Không thể xử lý yêu cầu.";
}

export function getApiErrorCorrelationId(error: unknown): string | null {
  if (!isApiError(error)) return null;
  return error.body.correlationId || null;
}

export interface ApiRequestOptions extends RequestInit {
  accessToken?: string;
  query?: QueryParams;
  idempotencyKey?: string;
  json?: unknown;
  onAuthMode?: (mode: string) => void;
}

// Pass credentials per request. Never persist tokens or provider keys in this module.
export async function apiResponse(
  path: `/api/v1/${string}`,
  options: ApiRequestOptions = {},
): Promise<Response> {
  const { accessToken, query, idempotencyKey, json, onAuthMode, ...init } =
    options;
  const headers = new Headers(init.headers);
  if (!headers.has("Accept")) headers.set("Accept", "application/json");
  if (json !== undefined || init.body) {
    headers.set("Content-Type", "application/json");
  }
  if (accessToken) {
    headers.set("Authorization", `Bearer ${accessToken}`);
  }
  if (idempotencyKey) {
    headers.set("Idempotency-Key", idempotencyKey);
  }

  const body = json !== undefined ? JSON.stringify(json) : init.body;
  const url = `${getCoreApiBaseUrl()}${path}${buildQueryString(query)}`;

  const response = await fetch(url, {
    ...init,
    body,
    headers,
    cache: "no-store",
  });

  const authMode =
    response.headers.get("X-ContextFlow-Mode") ??
    response.headers.get("X-ContextFlow-Auth-Mode");
  if (authMode && onAuthMode) {
    onAuthMode(authMode);
  }

  if (!response.ok) {
    const payload = (await response.json().catch(() => null)) as {
      error?: ApiErrorBody;
    } | null;
    throw new ApiError(
      response.status,
      payload?.error ?? {
        code: "HTTP_ERROR",
        message: "Không thể xử lý yêu cầu.",
        retryable: false,
        correlationId: response.headers.get("X-Correlation-Id") ?? "",
      },
    );
  }
  return response;
}

export async function apiRequest<T>(
  path: `/api/v1/${string}`,
  options?: ApiRequestOptions,
): Promise<T> {
  const response = await apiResponse(path, options);
  if (response.status === 204) return undefined as T;
  return response.json() as Promise<T>;
}
