import { useMemo } from "react";
import { useQuery, useMutation, useQueryClient } from "@tanstack/react-query";
import {
  downloadHighlightedReport,
  getContractReport,
  cancelAnalysis,
} from "../api/contracts";
import { useStore } from "../store/useStore";

export const useContractQueries = (
  contractId: string | null,
  accessToken: string | null,
) => {
  const { pollingCount, setPollingCount, isHydrated, isAnalyzing } = useStore();
  const MAX_POLLING = 20;

  // 1. 분석 결과 리포트 가져오기 및 폴링
  const analysisQuery = useQuery({
    queryKey: ["analysisReport", contractId, accessToken],
    queryFn: async () => {
      // enabled가 체크하지만, 혹시라도 호출될 경우 에러를 던지지 않고 중단
      if (!contractId || !accessToken) return null;

      const data = await getContractReport(contractId, accessToken);

      // 테스트용 콘솔 로그
      console.log(`[분석 폴링 테스트]`);
      console.log(`- 횟수: ${pollingCount + 1} / ${MAX_POLLING}`);
      console.log(`- 상태(status): ${data?.status}`);
      console.log(`- 데이터: ${JSON.stringify(data)}`);

      if (data?.status === "COMPLETED") {
        console.log("✅ 분석 완료!");
        return data;
      }

      setPollingCount((prev: number) => prev + 1);

      if (pollingCount + 1 >= MAX_POLLING) {
        console.error("❌ 분석 폴링 횟수 초과: 분석 실패 처리");
        throw new Error("ANALYSIS_TIMEOUT");
      }

      return data;
    },
    enabled: isHydrated && !!contractId && !!accessToken && isAnalyzing,
    // status가 COMPLETED가 아닐 때만 10초마다 다시 요청 (폴링)
    refetchInterval: (query) => {
      const data = query.state.data;
      if (data && data.status === "COMPLETED") {
        return false;
      }
      // 폴링 횟수 초과 시 중단
      if (pollingCount >= MAX_POLLING) {
        return false;
      }
      return 3000;
    },
    // COMPLETED 상태가 되면 폴링 중단 및 데이터 신선함 유지
    refetchIntervalInBackground: true,
    retry: (failureCount, error: any) => {
      // MSW 재연결이나 일시적 네트워크 불안정을 고려하여 모든 에러에 대해 5번 재시도
      if (failureCount < 5) {
        const status = error?.response?.status;
        console.warn(
          `[분석 쿼리] 에러 발생 (상태: ${status}, 횟수: ${failureCount + 1}/5). 재시도 중...`,
        );
        return true;
      }
      return false;
    },
    retryDelay: (attempt) => Math.min(1000 * 2 ** attempt, 10000),
  });

  // 2. 하이라이트 PDF 파일 가져오기
  const highlightQuery = useQuery({
    queryKey: ["highlightedContract", contractId, accessToken],
    queryFn: () => {
      if (!contractId || !accessToken) throw new Error("Missing credentials");
      return downloadHighlightedReport(contractId, accessToken);
    },
    enabled:
      !!contractId &&
      !!accessToken &&
      analysisQuery.data?.status === "COMPLETED",
  });

  // 3. 분석 취소 Mutation
  const queryClient = useQueryClient();
  const cancelMutation = useMutation({
    mutationFn: () => {
      // 컴포넌트 클로저에 있는 값 대신, 호출 시점의 가장 신선한 store 상태를 가져옴
      const state = useStore.getState();
      const cid = state.contractId || contractId;
      const token = state.accessToken || accessToken;

      if (!cid || !token) {
        console.error("❌ [Mutation] 취소 시도 중 ID 또는 토큰이 없음", {
          cid,
          token,
        });
        throw new Error("Missing credentials");
      }

      console.log("📡 [Mutation] API 요청 시작 ID:", cid);
      return cancelAnalysis(cid, token);
    },
    onSuccess: () => {
      // 취소 성공 시 관련 쿼리 무효화 또는 데이터 캐시 삭제
      queryClient.invalidateQueries({
        queryKey: ["analysisReport", contractId],
      });
      console.log("Analysis cancelled successfully");
    },
  });

  return useMemo(
    () => ({
      analysisQuery,
      highlightQuery,
      cancelMutation,
    }),
    [analysisQuery, highlightQuery, cancelMutation],
  );
};
