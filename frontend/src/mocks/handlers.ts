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
];
