import { useQuery } from "@tanstack/react-query";
import { downloadHighlightedReport, getContractReport } from "../api/contracts";

export const useContractQueries = (
  contractId: string | null,
  accessToken: string | null,
) => {
  // 1. 분석 결과 리포트 가져오기 및 폴링
  const analysisQuery = useQuery({
    queryKey: ["analysisReport", contractId],
    queryFn: () => {
      if (!contractId || !accessToken) throw new Error("Missing credentials");
      return getContractReport(contractId, accessToken);
    },
    enabled: !!contractId && !!accessToken,
    // status가 COMPLETED가 아닐 때만 10초마다 다시 요청 (폴링)
    refetchInterval: (query) => {
      const data = query.state.data;
      if (data && data.status === "COMPLETED") {
        return false;
      }
      return 10000;
    },
    // COMPLETED 상태가 되면 폴링 중단 및 데이터 신선함 유지
    refetchIntervalInBackground: true,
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
