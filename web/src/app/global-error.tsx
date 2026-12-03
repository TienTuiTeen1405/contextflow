"use client";

export default function GlobalError({
  reset,
}: {
  error: Error & { digest?: string };
  reset: () => void;
}) {
  return (
    <html lang="vi">
      <body className="bg-background text-foreground">
        <main className="mx-auto max-w-xl px-6 py-20">
          <h1 className="text-2xl font-semibold">Đã xảy ra sự cố hệ thống</h1>
          <p className="mt-3 text-sm text-muted-foreground">
            Không thể hiển thị ứng dụng. Vui lòng thử tải lại.
          </p>
          <button
            type="button"
            onClick={reset}
            className="mt-6 cursor-pointer rounded-lg bg-primary px-4 py-2 text-sm font-semibold text-white hover:bg-blue-700"
          >
            Thử lại
          </button>
        </main>
      </body>
    </html>
  );
}
