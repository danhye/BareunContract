export const DUMMY_PDF_BASE64 =
  "JVBERi0xLjcKMSAwIG9iaiA8PC9UeXBlL0NhdGFsb2cvUGFnZXMgMiAwIFI+PmVuZG9iaiAyIDAgb2JqIDw8L1R5cGUvUGFnZXMvS2lkc1szIDAgUl0vQ291bnQgMT4+ZW5kb2JqIDMgMCBvYmogPDwvVHlwZS9QYWdlL1BhcmVudCAyIDAgUi9NZWRpYUJveFswIDAgNjEyIDc5Ml0vUmVzb3VyY2VzPDwvRm9udDw8L0YxIDQgMCBSPj4+Pi9Db250ZW50cyA1IDAgUj4+ZW5kb2JqIDQgMCBvYmogPDwvVHlwZS9Gb250L1N1YnR5cGUvVHlwZTEvQmFzZUZvbnQvSGVsdmV0aWNhPj5lbmRvYmogNSAwIG9iaiA8PC9MZW5ndGggNDQ+PnN0cmVhbQpCVC9GMSAyNCBUZiAxMDAgNzAwIFRkIChBSSBBbmFseXNpcyBSZXBvcnQpIFRqIEVUCmVuZHN0cmVhbQplbmRvYmoKeHJlZgowIDYKMDAwMDAwMDAwMCA2NTUzNSBmCjAwMDAwMDAwMDkgMDAwMDAgbgowMDAwMDAwMDU2IDAwMDAwIG4KMDAwMDAwMDExMSAwMDAwMCBuCjAwMDAwMDAyMTIgMDAwMDAgbgowMDAwMDAwMjg0IDAwMDAwIG4KdHJhaWxlcgo8PC9TaXplIDYvUm9vdCAxIDAgUj4+CnN0YXJ0eHJlZgozNzgKJSVFT0YK";

export const MOCK_ANALYSIS_REPORT = {
  status: "COMPLETED",
  fileName: "2026_가맹계약서_원본.pdf",
  reportInfo: {
    brandName: "(주)OOO 가맹본부",
    analysisDate: "2026-01-27",
  },
  results: [
    {
      cid: "uuid-chunk-012",
      tag: "interior",
      tagName: "점포환경개선",
      text: "제 5조 가맹본부는 점포의 인테리어 시공 시 특정 업체를 지정할 수 있다.",
      aiAnalysis:
        "해당 조항은 가맹본부가 특정 시공업체 이용을 강제하고 있어 가맹사업법 위반 소지가 있습니다. 점주의 시공권 보장을 요구해야 합니다.",
      negotiationScript:
        "가맹사업법 제12조에 명시된 가맹점주의 선택권을 존중해 주시기 바랍니다. 특정 업체 지정이 아닌 기준 충족 시 점주가 직접 선정할 수 있도록 수정을 요청합니다.",
      checkItem: "인테리어: 특정 업체 강요 여부 확인 및 점주 시공권 보장",
    },
  ],
  finalChecklist: [
    {
      title: "인테리어 시공권 확보",
      content: "본사 지정 업체 강요 여부 확인 및 점주 시공권 보장 요청",
    },
  ],
};
