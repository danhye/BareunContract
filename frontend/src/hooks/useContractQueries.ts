import { useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { downloadHighlightedReport, getContractReport } from "../api/contracts";

export const useContractQueries = (
  contractId: string | null,
  accessToken: string | null,
) => {
  const [pollingCount, setPollingCount] = useState(0);
  const MAX_POLLING = 30;

  // 1. 분석 결과 리포트 가져오기 및 폴링
  const analysisQuery = useQuery({
    queryKey: ["analysisReport", contractId],
    queryFn: async () => {
      if (!contractId || !accessToken) throw new Error("Missing credentials");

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

      setPollingCount((prev) => prev + 1);

      if (pollingCount + 1 >= MAX_POLLING) {
        console.error("❌ 분석 폴링 횟수 초과: 분석 실패 처리");
        throw new Error("ANALYSIS_TIMEOUT");
      }

      return data;
    },
    enabled: !!contractId && !!accessToken,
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
    retry: false, // 폴링 중 타임아웃 에러 시 재시도하지 않음 (바로 에러 화면 노출)
  });

  // 2. 하이라이트 PDF 파일 가져오기
  const highlightQuery = useQuery({
    queryKey: ["highlightedContract", contractId],
    queryFn: () => {
      if (!contractId || !accessToken) throw new Error("Missing credentials");
      return downloadHighlightedReport(contractId, accessToken);
    },
    enabled:
      !!contractId &&
      !!accessToken &&
      analysisQuery.data?.status === "COMPLETED",
  });

  return { analysisQuery, highlightQuery };
};
