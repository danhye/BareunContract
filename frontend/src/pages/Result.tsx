import { useRef } from "react";
import {
  AlertCircle,
  CheckCircle,
  AlertTriangle,
  TrendingDown,
  Info,
  Download,
} from "lucide-react";
import { cn } from "../lib/utils";
import html2canvas from "html2canvas";
import jsPDF from "jspdf";

const Result = () => {
  const resultRef = useRef<HTMLDivElement>(null);

  // Mock Data
  const reportData = {
    score: 65,
    grade: "주의",
    gradeColor: "text-amber-500",
    summary:
      "전반적으로 양호하나, 위약금 및 영업지역 보호 조항에서 독소 조항이 발견되었습니다.",
    risks: [
      {
        id: 1,
        type: "danger",
        title: "영업지역 보호 조항 누락",
        content:
          "가맹본부는 가맹점사업자의 영업에 지장을 주지 않도록 일정 거리 내 신규 가맹점 설립을 제한할 의무가 있습니다. (제 2조)",
      },
      {
        id: 2,
        type: "warning",
        title: "과도한 위약금 설정",
        content:
          "중도 해지 시 잔여 기간 로열티의 300%를 지급해야 한다는 조항은 통상적인 위약금 수준을 초과합니다. (제 4조)",
      },
      {
        id: 3,
        type: "warning",
        title: "불공정 물품 구매 강제",
        content:
          "모든 물품을 본사 지정처에서만 구매하도록 강제하는 것은 거래상 지위 남용에 해당할 수 있습니다. (제 5조)",
      },
    ],
    brandStats: {
      growth: "+15%",
      closingRate: "3.2%",
      avgRevenue: "2,500만원",
      industryAvg: {
        closingRate: "5.0%",
        revenue: "2,100만원",
      },
    },
  };

  const downloadPDF = async () => {
    if (!resultRef.current) return;

    try {
      const element = resultRef.current;
      const canvas = await html2canvas(element, {
        scale: 2, // Higher quality
        useCORS: true,
        logging: false,
        backgroundColor: "#ffffff",
      });

      const imgData = canvas.toDataURL("image/png");
      const pdf = new jsPDF({
        orientation: "portrait",
        unit: "px",
        format: [canvas.width / 2, canvas.height / 2],
      });

      pdf.addImage(imgData, "PNG", 0, 0, canvas.width / 2, canvas.height / 2);
      pdf.save(`계약분석결과_${new Date().toLocaleDateString()}.pdf`);
    } catch (error) {
      console.error("PDF generation failed:", error);
    }
  };

  return (
    <div className="h-full relative flex flex-col">
      <div className="flex-1 overflow-y-auto w-full scroll-smooth bg-white">
        <div
          ref={resultRef}
          className="p-6 pb-24 space-y-6 animate-in slide-in-from-bottom-4 duration-700"
        >
          {/* Header with Disclaimer */}
          <div className="bg-slate-100 p-4 rounded-2xl flex items-start space-x-3 text-xs text-slate-500 border border-slate-200/50">
            <Info className="w-4 h-4 flex-none mt-0.5 text-slate-400" />
            <p className="leading-relaxed">
              본 분석 결과는 인공지능에 기반한 참고 자료이며, 법적 효력은
              없습니다. 최종 결정 전 반드시 법률 전문가와 상담하시기 바랍니다.
            </p>
          </div>

          {/* Summary Score Card */}
          <section className="bg-white rounded-[32px] p-8 shadow-sm border border-slate-100 text-center relative overflow-hidden">
            <div className="absolute top-0 left-0 w-full h-2 bg-gradient-to-r from-amber-400 to-orange-500"></div>
            <h2 className="text-lg font-bold text-slate-800 mb-6">
              계약 안전성 점수
            </h2>

            <div className="mb-6 relative inline-block">
              <svg className="w-44 h-44 transform -rotate-90">
                <circle
                  className="text-slate-50"
                  strokeWidth="14"
                  stroke="currentColor"
                  fill="transparent"
                  r="74"
                  cx="88"
                  cy="88"
                />
                <circle
                  className="text-amber-500 transition-all duration-1000 ease-out"
                  strokeWidth="14"
                  strokeDasharray={465}
                  strokeDashoffset={465 - (465 * 65) / 100}
                  strokeLinecap="round"
                  stroke="currentColor"
                  fill="transparent"
                  r="74"
                  cx="88"
                  cy="88"
                />
              </svg>
              <div className="absolute inset-0 flex flex-col items-center justify-center">
                <span className="text-5xl font-black text-slate-900 tracking-tight">
                  {reportData.score}
                </span>
                <span
                  className={cn(
                    "text-xl font-bold mt-1",
                    reportData.gradeColor,
                  )}
                >
                  {reportData.grade}
                </span>
              </div>
            </div>

            <div className="bg-slate-50 p-5 rounded-2xl border border-slate-100/50">
              <p className="text-slate-800 leading-relaxed font-semibold text-lg italic">
                "{reportData.summary}"
              </p>
            </div>
          </section>

          {/* Contract Risk Scanner */}
          <section className="space-y-4">
            <div className="flex items-center justify-between px-1">
              <h3 className="text-xl font-bold text-slate-900">
                독소조항 스캔 결과
              </h3>
              <span className="text-xs font-bold px-3 py-1.5 bg-red-50 text-red-600 rounded-full border border-red-100">
                3건 발견
              </span>
            </div>

            <div className="space-y-4">
              {reportData.risks.map((risk) => (
                <div
                  key={risk.id}
                  className="bg-white p-5 rounded-2xl border border-slate-100 shadow-sm hover:border-slate-200 transition-all"
                >
                  <div className="flex items-center space-x-3 mb-3">
                    <div
                      className={cn(
                        "p-2 rounded-xl",
                        risk.type === "danger"
                          ? "bg-red-50"
                          : risk.type === "warning"
                            ? "bg-amber-50"
                            : "bg-emerald-50",
                      )}
                    >
                      {risk.type === "danger" && (
                        <AlertCircle className="w-5 h-5 text-red-500" />
                      )}
                      {risk.type === "warning" && (
                        <AlertTriangle className="w-5 h-5 text-amber-500" />
                      )}
                      {risk.type === "success" && (
                        <CheckCircle className="w-5 h-5 text-emerald-500" />
                      )}
                    </div>
                    <span className="font-bold text-slate-900 text-lg">
                      {risk.title}
                    </span>
                  </div>
                  <p className="text-slate-600 text-[15px] leading-relaxed pl-12 border-l-2 border-slate-50 ml-6">
                    {risk.content}
                  </p>
                </div>
              ))}
            </div>
          </section>
        </div>
      </div>

      {/* Download Button Container */}
      <div className="absolute bottom-6 left-0 right-0 px-6 z-20 pointer-events-none">
        <button
          onClick={downloadPDF}
          className="w-full bg-slate-900 text-white py-4 rounded-2xl font-bold shadow-2xl flex items-center justify-center space-x-2 hover:bg-slate-800 transition-all active:scale-[0.98] pointer-events-auto ring-4 ring-white/20"
        >
          <Download className="w-5 h-5" />
          <span>분석 결과 리포트 다운로드 (.pdf)</span>
        </button>
      </div>
    </div>
  );
};

export default Result;
