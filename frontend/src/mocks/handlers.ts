import { http, HttpResponse } from "msw";

const base64ToUint8Array = (base64: string) => {
  const binaryString = atob(base64);
  const bytes = new Uint8Array(binaryString.length);
  for (let i = 0; i < binaryString.length; i++) {
    bytes[i] = binaryString.charCodeAt(i);
  }
  return bytes;
};

// 검증된 최소 사양 1페이지 PDF (Warning 없음)
const DUMMY_PDF_BASE64 =
  "JVBERi0xLjcKMSAwIG9iaiA8PC9UeXBlL0NhdGFsb2cvUGFnZXMgMiAwIFI+PmVuZG9iaiAyIDAgb2JqIDw8L1R5cGUvUGFnZXMvS2lkc1szIDAgUl0vQ291bnQgMT4+ZW5kb2JqIDMgMCBvYmogPDwvVHlwZS9QYWdlL1BhcmVudCAyIDAgUi9NZWRpYUJveFswIDAgNjEyIDc5Ml0vUmVzb3VyY2VzPDwvRm9udDw8L0YxIDQgMCBSPj4+Pi9Db250ZW50cyA1IDAgUj4+ZW5kb2JqIDQgMCBvYmogPDwvVHlwZS9Gb250L1N1YnR5cGUvVHlwZTEvQmFzZUZvbnQvSGVsdmV0aWNhPj5lbmRvYmogNSAwIG9iaiA8PC9MZW5ndGggNDQ+PnN0cmVhbQpCVC9GMSAyNCBUZiAxMDAgNzAwIFRkIChBSSBBbmFseXNpcyBSZXBvcnQpIFRqIEVUCmVuZHN0cmVhbQplbmRvYmoKeHJlZgowIDYKMDAwMDAwMDAwMCA2NTUzNSBmCjAwMDAwMDAwMDkgMDAwMDAgbgowMDAwMDAwMDU2IDAwMDAwIG4KMDAwMDAwMDExMSAwMDAwMCBuCjAwMDAwMDAyMTIgMDAwMDAgbgowMDAwMDAwMjg0IDAwMDAwIG4KdHJhaWxlcgo8PC9TaXplIDYvUm9vdCAxIDAgUj4+CnN0YXJ0eHJlZgozNzgKJSVFT0YK";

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
    async ({ request, params }) => {
      const { contractId } = params;
      const accessToken = request.headers.get("X-ACCESS-TOKEN");

      if (!accessToken) {
        return new HttpResponse(null, { status: 401 });
      }

      const minimalPdf = base64ToUint8Array(DUMMY_PDF_BASE64);

      return new HttpResponse(minimalPdf, {
        headers: {
          "Content-Type": "application/pdf",
          "Content-Disposition": `attachment; filename="analysis_report_${contractId}.pdf"`,
          "Cache-Control": "no-store",
        },
      });
    },
  ),

  http.get(
    "/api/contracts/:contractId/download/highlight",
    async ({ request, params }) => {
      const { contractId } = params;
      const accessToken = request.headers.get("X-ACCESS-TOKEN");

      if (!accessToken) {
        return HttpResponse.json(
          {
            errorCode: "UNAUTHORIZED",
            message: "인증 토큰이 누락되었습니다.",
            path: `/api/contracts/${contractId}/download/highlight`,
            timestamp: new Date().toISOString(),
          },
          { status: 401 },
        );
      }

      // 404 Not Found 시뮬레이션
      if (contractId === "c_error_404") {
        return HttpResponse.json(
          {
            errorCode: "CONTRACT_NOT_FOUND",
            message: "계약서가 없거나 만료되었습니다.",
            path: `/api/contracts/${contractId}/download/highlight`,
            timestamp: new Date().toISOString(),
          },
          { status: 404 },
        );
      }

      // 409 Conflict 시뮬레이션
      if (contractId === "c_error_409") {
        return HttpResponse.json(
          {
            errorCode: "ANALYSIS_NOT_COMPLETED",
            message: "분석이 완료되지 않았습니다.",
            path: `/api/contracts/${contractId}/download/highlight`,
            timestamp: new Date().toISOString(),
          },
          { status: 409 },
        );
      }

      // 500 Internal Server Error 시뮬레이션
      if (contractId === "c_error_500") {
        return HttpResponse.json(
          {
            errorCode: "INTERNAL_SERVER_ERROR",
            message: "서버 내부 오류가 발생했습니다.",
            path: `/api/contracts/${contractId}/download/highlight`,
            timestamp: new Date().toISOString(),
          },
          { status: 500 },
        );
      }

      const minimalPdf = base64ToUint8Array(DUMMY_PDF_BASE64);

      return new HttpResponse(minimalPdf, {
        headers: {
          "Content-Type": "application/pdf",
          "Content-Disposition": `attachment; filename="highlighted_contract_${contractId}.pdf"`,
          "Cache-Control": "no-store",
        },
      });
    },
  ),
];
