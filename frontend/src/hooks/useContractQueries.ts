import { useQuery } from "@tanstack/react-query";
import { downloadHighlightedReport } from "../api/contracts";

export const useContractQueries = (
  contractId: string | null,
  accessToken: string | null,
) => {
  // 1. 분석 결과 리포트 가져오기
  const analysisQuery = useQuery({
    queryKey: ["analysisReport", contractId],
    queryFn: () => {
      if (!contractId || !accessToken) throw new Error("Missing credentials");
      // 실제 API에서는 분석 결과 JSON을 가져오는 엔드포인트를 호출하겠지만,
      // 현재는 mock 데이터를 반환하거나 downloadReport의 메타데이터를 활용한다고 가정합니다.
      // 여기서는 Result.tsx의 reportData와 동일한 형식을 반환하도록 합니다.
      return {
        totalRisks: 3,
        summaryText:
          "안녕하세요! 계약서 분석을 완료했습니다. '프랜차이즈 가맹 계약서'를 철저히 검토했습니다.\n\n중요한 위험 조항 2건이 발견되었습니다. 영업지역 보호 및 위약금 관련 내용입니다. 아래 조항들을 확인해보세요.",
        risks: [
          {
            id: 1,
            title: "영업지역 보호 조항 미비",
            content:
              "제 2조 (영업지역) 가맹본부는 가맹점사업자의 영업지역을 설정하지 않으며, 인근 지역에 신규 가맹점을 설립할 수 있다.",
            law: "가맹사업법 제12조",
            advice:
              "이 조항은 가맹점의 상권을 전혀 보호하지 않고 있습니다. 반드시 일정한 영업지역을 설정하고 독점권을 보장받도록 수정해야 합니다.",
            page: 1,
          },
          {
            id: 2,
            title: "과도한 위약금 감지",
            content:
              "제 4조 (위약금) 가맹점사업자가 계약 기간 중 중도 해지할 경우, 잔여 기간 로열티의 300%를 위약금으로 지불해야 한다.",
            law: "공정거래법 제23조",
            advice:
              "표준 계약서 대비 위약금이 지나치게 높습니다. 통상적인 수준(잔여 기간 10~20%)으로 낮추거나 삭제를 요청하는 것이 좋습니다.",
            page: 2,
          },
        ],
      };
    },
    enabled: !!contractId && !!accessToken,
  });

  // 2. 하이라이트 PDF 파일 가져오기
  const highlightQuery = useQuery({
    queryKey: ["highlightedContract", contractId],
    queryFn: () => {
      if (!contractId || !accessToken) throw new Error("Missing credentials");
      return downloadHighlightedReport(contractId, accessToken);
    },
    enabled: !!contractId && !!accessToken,
  });

  return { analysisQuery, highlightQuery };
};
