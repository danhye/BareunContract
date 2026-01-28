# MSW(Mock Service Worker) 사용 가이드

이 프로젝트는 API 모킹을 위해 MSW를 사용합니다. MSW는 서비스 워커를 사용하여 네트워크 요청을 가로채고 가짜 응답을 반환합니다.

## 1. 폴더 구조

```text
src/
  mocks/
    browser.ts   # 브라우저용 MSW 워커 설정
    handlers.ts  # API 핸들러 정의 (모킹할 API는 여기에 추가)
public/
  mockServiceWorker.js # MSW 서비스 워커 파일 (수정 금지)
```

## 2. 새로운 API 모킹하기

`src/mocks/handlers.ts` 파일의 `handlers` 배열에 새로운 핸들러를 추가하면 됩니다.

### 예시: GET 요청 모킹

```typescript
import { http, HttpResponse } from "msw";

export const handlers = [
  http.get("/api/user", () => {
    return HttpResponse.json({
      id: 1,
      name: "홍길동",
      email: "hong@example.com",
    });
  }),
];
```

### 예시: POST 요청 모킹

```typescript
http.post("/api/login", async ({ request }) => {
  const info = await request.json();
  return HttpResponse.json(
    {
      message: "로그인 성공",
      user: info,
    },
    { status: 200 },
  );
});
```

## 3. MSW 활성화 확인

1. `npm run dev` 실행
2. 브라우저 개발자 도구(F12) -> Console 탭 확인
3. `[MSW] Mocking enabled.` 메시지가 보이면 성공입니다.

## 4. 특징

- **개발 환경(DEV)에서만 동작**: `src/main.tsx` 설정에 의해 개발 환경에서만 활성화됩니다.
- **네트워크 탭 확인 가능**: 실제 네트워크 요청이 발생하는 것처럼 브라우저의 Network 탭에서 확인할 수 있습니다.

## 5. 트러블슈팅 (에러 해결)

### `TypeError: Failed to fetch` 에러가 발생하는 경우

브라우저에 이전 서비스 워커가 남아있거나 Vite의 최적화 과정에서 충돌이 날 수 있습니다. 다음 순서대로 시도해 보세요.

1.  **강력 새로고침**: `Ctrl + Shift + R` (또는 `Cmd + Shift + R`)을 눌러 캐시를 무시하고 새로고침합니다.
2.  **서비스 워커 직접 해제**:
    - 브라우저 개발자 도구(F12) -> **Application** 탭 접속
    - 왼쪽 메뉴에서 **Service Workers** 클릭
    - `Unregister` 버튼을 눌러 기존 워커를 해제한 후 페이지를 새로고침합니다.
3.  **Vite 서버 재시작**: 터미널에서 `npm run dev`를 종료했다가 다시 실행합니다.
