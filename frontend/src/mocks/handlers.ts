import { http, HttpResponse } from "msw";

export const handlers = [
  http.post("/api/contracts/upload", async ({ request }) => {
    const data = await request.formData();
    const file = data.get("file") as File;
    const filename = data.get("filename") as string;

    if (!file) {
      return HttpResponse.json(
        {
          errorCode: "FILE_NOT_FOUND",
          message: "파일이 없습니다.",
          path: "/api/contracts/upload",
          timestamp: new Date().toISOString(),
        },
        { status: 400 },
      );
    }

    // 업로드 성공 시뮬레이션
    return HttpResponse.json(
      {
        contractId: "c_mock_12345",
        accessToken: "at_mock_access_token",
        originalFileName: filename || file.name,
        uploadedAt: new Date().toISOString(),
      },
      { status: 200 },
    );
  }),

  http.get(
    "/api/contracts/:contractId/download/report",
    async ({ request }) => {
      const accessToken = request.headers.get("X-ACCESS-TOKEN");

      if (!accessToken) {
        return new HttpResponse(null, { status: 401 });
      }

      // 더미 PDF 바이너리 데이터
      const dummyPdfContent =
        "%PDF-1.4\n1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << >> /Contents 4 0 R >>\nendobj\n4 0 obj\n<< /Length 51 >>\nstream\nBT /F1 24 Tf 100 700 Td (AI Analysis Report) Tj ET\nendstream\nendobj\nxref\n0 5\n0000000000 65535 f\n0000000009 00000 n\n0000000056 00000 n\n0000000111 00000 n\n0000000212 00000 n\ntrailer\n<< /Size 5 /Root 1 0 R >>\nstartxref\n311\n%%EOF";
      const minimalPdf = new TextEncoder().encode(dummyPdfContent);

      return new HttpResponse(minimalPdf, {
        headers: {
          "Content-Type": "application/pdf",
          "Content-Disposition": 'attachment; filename="analysis_report.pdf"',
        },
      });
    },
  ),
];
