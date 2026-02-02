import { http, HttpResponse, delay } from "msw";
import { DUMMY_PDF_BASE64, MOCK_ANALYSIS_REPORT } from "./mockData";

const base64ToUint8Array = (base64: string) => {
  const binaryString = atob(base64);
  const bytes = new Uint8Array(binaryString.length);
  for (let i = 0; i < binaryString.length; i++) {
    bytes[i] = binaryString.charCodeAt(i);
  }
  return bytes;
};

// 분석 상태 추적을 위한 맵 (데모용)
const analysisStatusMap = new Map<string, number>();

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
    const checkName = filename || file.name;

    // 400 Bad Request 시뮬레이션
    if (checkName.includes("400")) {
      return HttpResponse.json(
        {
          errorCode: "INVALID_FILE",
          message: "파일 형식이 올바르지 않거나 손상되었습니다.",
          path: "/api/contracts/upload",
          timestamp: new Date().toISOString(),
        },
        { status: 400 },
      );
    }

    // 413 Payload Too Large 시뮬레이션
    if (checkName.includes("413")) {
      return HttpResponse.json(
        {
          errorCode: "FILE_TOO_LARGE",
          message: "파일 크기가 제한을 초과했습니다.",
          path: "/api/contracts/upload",
          timestamp: new Date().toISOString(),
        },
        { status: 413 },
      );
    }

    // 500 Internal Server Error 시뮬레이션
    if (checkName.includes("500")) {
      return HttpResponse.json(
        {
          errorCode: "SERVER_ERROR",
          message: "서버 내부 오류가 발생했습니다.",
          path: "/api/contracts/upload",
          timestamp: new Date().toISOString(),
        },
        { status: 500 },
      );
    }

    return HttpResponse.json(
      {
        data: {
          contractId: "c_mock_12345",
          accessToken: "at_mock_access_token",
          originalFileName: filename || file.name,
          uploadedAt: new Date().toISOString(),
        },
      },
      { status: 201 },
    );
  }),

  http.get(
    "/api/contracts/:contractId/download/report",
    async ({ request, params }) => {
      const { contractId } = params;
      const accessToken = request.headers.get("X-ACCESS-TOKEN");

      if (!accessToken || contractId === "c_error_401") {
        return HttpResponse.json(
          {
            errorCode: "UNAUTHORIZED",
            message: "인증 토큰이 누락되었습니다.",
            path: `/api/contracts/${contractId}/download/report`,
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
            path: `/api/contracts/${contractId}/download/report`,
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
            path: `/api/contracts/${contractId}/download/report`,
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
            message:
              "서버 내부 오류가 발생했습니다.\n잠시 후 다시 시도해주세요.",
            path: `/api/contracts/${contractId}/download/report`,
            timestamp: new Date().toISOString(),
          },
          { status: 500 },
        );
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

      if (!accessToken || contractId === "c_error_401") {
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
            message:
              "서버 내부 오류가 발생했습니다.\n잠시 후 다시 시도해주세요.",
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

  http.get("/api/contracts/:contractId/report", async ({ request, params }) => {
    const { contractId } = params as { contractId: string };
    const accessToken = request.headers.get("X-ACCESS-TOKEN");

    // 네트워크 지연 시뮬레이션 (1초)
    await delay(1000);

    // 401 Unauthorized: 접근 토큰 오류
    if (contractId === "c_error_401" || !accessToken) {
      return HttpResponse.json(
        {
          errorCode: "UNAUTHORIZED",
          message: "인증 토큰이 누락되었습니다.",
          path: `/api/contracts/${contractId}/report`,
          timestamp: new Date().toISOString(),
        },
        { status: 401 },
      );
    }

    // 404 Not Found: 계약서 없음 / 만료
    if (contractId === "c_error_404") {
      return HttpResponse.json(
        {
          errorCode: "CONTRACT_NOT_FOUND",
          message: "계약서가 없거나 만료되었습니다.",
          path: `/api/contracts/${contractId}/report`,
          timestamp: new Date().toISOString(),
        },
        { status: 404 },
      );
    }

    // 409 Conflict: 분석 미완료
    if (contractId === "c_error_409") {
      return HttpResponse.json(
        {
          errorCode: "ANALYSIS_NOT_COMPLETED",
          message: "분석이 완료되지 않았습니다.",
          path: `/api/contracts/${contractId}/report`,
          timestamp: new Date().toISOString(),
        },
        { status: 409 },
      );
    }

    // 500 Internal Server Error: 서버 내부 오류 발생
    if (contractId === "c_error_500") {
      return HttpResponse.json(
        {
          errorCode: "INTERNAL_SERVER_ERROR",
          message: "서버 내부 오류가 발생했습니다.\n잠시 후 다시 시도해주세요.",
          path: `/api/contracts/${contractId}/report`,
          timestamp: new Date().toISOString(),
        },
        { status: 500 },
      );
    }

    // 폴링 시뮬레이션: 3번째 요청부터 COMPLETED 반환
    const count = (analysisStatusMap.get(contractId) || 0) + 1;
    analysisStatusMap.set(contractId, count);

    if (count < 3) {
      return HttpResponse.json({
        statusCode: 200,
        message: "분석 중",
        data: {
          contractId,
          status: "ANALYZING",
          fileName: "2026_가맹계약서_원본.pdf",
          reportInfo: null,
          results: [],
          finalChecklist: [], // 초기값 빈 배열
        },
      });
    }

    return HttpResponse.json({
      statusCode: 200,
      message: "분석 완료",
      data: {
        contractId,
        ...MOCK_ANALYSIS_REPORT,
      },
    });
  }),
];
