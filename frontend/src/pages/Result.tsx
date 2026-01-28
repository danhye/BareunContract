import { useRef, useState, useEffect } from "react";
import {
  AlertTriangle,
  FileText,
  MessageSquare,
  ChevronRight,
  Download,
  Plus,
  Minus,
  RefreshCw,
  MessageCircle,
} from "lucide-react";
import { cn } from "../lib/utils";
import { useStore } from "../store/useStore";
import { downloadReport } from "../api/contracts";
import { Document, Page, pdfjs } from "react-pdf";
import { motion, AnimatePresence } from "framer-motion";

// Set worker correctly for Vite
pdfjs.GlobalWorkerOptions.workerSrc = `//unpkg.com/pdfjs-dist@${pdfjs.version}/build/pdf.worker.min.mjs`;

const PdfSkeleton = ({ width }: { width: number }) => (
  <div
    className="bg-white shadow-lg animate-pulse mb-4 flex flex-col p-8 space-y-6 shrink-0"
    style={{ width, height: width * 1.41 }}
  >
    <div className="h-8 bg-slate-100 rounded w-3/4 mb-8" />
    <div className="space-y-4">
      <div className="h-4 bg-slate-100 rounded w-full" />
      <div className="h-4 bg-slate-100 rounded w-full" />
      <div className="h-4 bg-slate-100 rounded w-5/6" />
      <div className="h-4 bg-slate-100 rounded w-full" />
    </div>
    <div className="pt-8 space-y-4">
      <div className="h-4 bg-slate-100 rounded w-full" />
      <div className="h-4 bg-slate-100 rounded w-11/12" />
      <div className="h-4 bg-slate-100 rounded w-full" />
    </div>
    <div className="flex justify-between pt-12">
      <div className="h-6 bg-slate-100 rounded w-24" />
      <div className="h-6 bg-slate-100 rounded w-24" />
    </div>
  </div>
);

// Mock Data matching the image style
const reportData = {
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

const containerVariants = {
  hidden: { opacity: 0 },
  visible: {
    opacity: 1,
    transition: {
      staggerChildren: 0.3,
    },
  },
} as const;

const itemVariants = {
  hidden: { opacity: 0, y: 30 },
  visible: {
    opacity: 1,
    y: 0,
    transition: {
      type: "spring",
      stiffness: 100,
      damping: 12,
    },
  },
} as const;

const Result = () => {
  const { file, hasTypedSummary, setHasTypedSummary, contractId, accessToken } =
    useStore();
  const resultRef = useRef<HTMLDivElement>(null);
  const pdfContainerRef = useRef<HTMLDivElement>(null);
  const [activeTab, setActiveTab] = useState<"report" | "pdf">("report");
  const [isDownloading, setIsDownloading] = useState(false);
  const [displayedSummary, setDisplayedSummary] = useState(
    hasTypedSummary ? reportData.summaryText : "",
  );
  const [isTypingComplete, setIsTypingComplete] = useState(hasTypedSummary);

  // PDF State
  const [pdfNumPages, setPdfNumPages] = useState<number>(0);
  const [pdfContainerWidth, setPdfContainerWidth] = useState<number>(0);
  const [pdfScale, setPdfScale] = useState(1.0);

  // Modal State
  const [selectedLegalClause, setSelectedLegalClause] = useState<{
    id: number;
    title: string;
    content: string;
    law: string;
    advice?: string;
  } | null>(null);

  useEffect(() => {
    if (pdfContainerRef.current) {
      setPdfContainerWidth(pdfContainerRef.current.clientWidth);
    }
  }, [activeTab]);

  useEffect(() => {
    if (activeTab === "report" && !hasTypedSummary) {
      setDisplayedSummary("");
      setIsTypingComplete(false);
      const fullText = reportData.summaryText;
      let currentIndex = 0;

      const timer = setInterval(() => {
        if (currentIndex < fullText.length) {
          setDisplayedSummary(fullText.slice(0, currentIndex + 1));
          currentIndex++;
        } else {
          clearInterval(timer);
          setIsTypingComplete(true);
          setHasTypedSummary(true);
        }
      }, 30);

      return () => clearInterval(timer);
    }
  }, [activeTab, hasTypedSummary, setHasTypedSummary]);

  const downloadPDF = async () => {
    if (!contractId || !accessToken || isDownloading) return;
    setIsDownloading(true);

    try {
      const blob = await downloadReport(contractId, accessToken);
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `AI_계약_분석_리포트_${new Date().toLocaleDateString()}.pdf`;
      document.body.appendChild(a);
      a.click();
      window.URL.revokeObjectURL(url);
      document.body.removeChild(a);
    } catch (error) {
      console.error("PDF download failed:", error);
    } finally {
      setIsDownloading(false);
    }
  };

  const handleShowOriginal = (riskId: number) => {
    const risk = reportData.risks.find((r) => r.id === riskId);
    if (risk) {
      setSelectedLegalClause({
        id: risk.id,
        title: risk.title,
        content: risk.content,
        law: risk.law,
        advice: risk.advice,
      });
    }
  };

  return (
    <div className="h-full relative flex flex-col bg-slate-50 overflow-hidden">
      {/* Tab Switcher (Styled like Chat.tsx) */}
      <div className="px-6 py-3 bg-white flex justify-center flex-none z-20 border-b border-slate-100">
        <div className="bg-slate-100 p-1 rounded-2xl flex w-full max-w-sm relative shadow-inner">
          {[
            { id: "report", label: "분석 결과", icon: MessageSquare },
            { id: "pdf", label: "계약서 원본", icon: FileText },
          ].map((tab) => {
            const isActive = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                onClick={() => setActiveTab(tab.id as any)}
                className={cn(
                  "flex-1 py-2 text-sm font-bold flex items-center justify-center space-x-1.5 transition-all relative z-10 rounded-xl",
                  isActive
                    ? "text-slate-800"
                    : "text-slate-400 hover:text-slate-600",
                )}
              >
                {isActive && (
                  <motion.div
                    layoutId="activeTabResult"
                    className="absolute inset-0 bg-white rounded-xl shadow-sm z-[-1]"
                    transition={{ type: "spring", bounce: 0.2, duration: 0.6 }}
                  />
                )}
                <tab.icon className="w-4 h-4" />
                <span>{tab.label}</span>
              </button>
            );
          })}
        </div>
      </div>

      {/* Main Content Area */}
      <div className="flex-1 overflow-y-auto relative min-h-0">
        <AnimatePresence mode="wait">
          {activeTab === "report" ? (
            <motion.div
              key="report"
              initial={{ opacity: 0, x: -10 }}
              animate={{ opacity: 1, x: 0 }}
              exit={{ opacity: 0, x: -10 }}
              className="flex flex-col h-full overflow-hidden"
              ref={resultRef}
            >
              {/* Banner matching the image - Fixed at top of tab */}
              <div className="bg-white border-b border-slate-200 flex-none z-30 shadow-sm shadow-slate-100/50">
                <div className="px-5 py-3.5 flex items-center justify-between relative bg-white">
                  <div className="flex items-center space-x-3">
                    <div className="bg-red-50 p-2 rounded-full border border-red-100">
                      <AlertTriangle className="w-5 h-5 text-red-500" />
                    </div>
                    <div>
                      <h3 className="text-[15px] font-bold text-slate-800">
                        위험 조항{" "}
                        <span className="text-red-500">
                          {reportData.totalRisks}건
                        </span>
                        이 감지되었습니다
                      </h3>
                      <p className="text-xs text-slate-400 font-medium">
                        전체 분석 완료
                      </p>
                    </div>
                  </div>
                </div>
              </div>

              {/* Scrollable Content Area */}
              <div className="flex-1 overflow-y-auto pb-32">
                <div className="px-5 pt-6 space-y-6">
                  {/* Summary Bubble (Standard Chat Bubble look) */}
                  <div className="bg-white p-5 rounded-[24px] rounded-tl-none border border-slate-200/60 shadow-sm relative transition-all duration-300">
                    <p className="text-[15px] text-slate-700 leading-relaxed font-medium whitespace-pre-wrap min-h-[3em]">
                      {displayedSummary}
                    </p>
                    {/* SVG Tail for Pixel Perfection */}
                    <div className="absolute top-[-1px] left-[-11px] w-[12px] h-[12px] pointer-events-none">
                      <svg
                        width="12"
                        height="12"
                        viewBox="0 0 12 12"
                        fill="none"
                        xmlns="http://www.w3.org/2000/svg"
                      >
                        <path d="M12 0H0C5 0 12 12 12 12V0Z" fill="white" />
                        <path
                          d="M12 0H0C5 0 12 12 12 12"
                          stroke="rgba(226, 232, 240, 0.6)"
                          strokeWidth="1.2"
                        />
                      </svg>
                    </div>
                  </div>

                  {/* Risk Cards with staggered animation - Triggered after typing */}
                  <motion.div
                    variants={containerVariants}
                    initial="hidden"
                    animate={isTypingComplete ? "visible" : "hidden"}
                    className="space-y-6"
                  >
                    {reportData.risks.map((risk) => (
                      <motion.div
                        key={risk.id}
                        variants={itemVariants}
                        className="bg-white border-[4px] border-amber-300 rounded-[28px] p-5 shadow-lg shadow-amber-100/50 space-y-4"
                      >
                        <div className="flex items-center space-x-2 text-amber-600 font-black tracking-tight cursor-default">
                          <AlertTriangle className="w-6 h-6 fill-amber-100" />
                          <span className="text-lg">위험 조항 감지됨</span>
                          <ChevronRight className="w-5 h-5 ml-auto text-amber-400" />
                        </div>

                        <div className="bg-slate-50 border border-slate-100 p-4 rounded-xl">
                          <p className="text-[14px] text-slate-700 leading-relaxed font-medium">
                            {risk.content}
                          </p>
                        </div>

                        <button
                          onClick={() => handleShowOriginal(risk.id)}
                          className="w-full bg-gradient-to-r from-[#3b82f6] to-[#2563eb] text-white py-3.5 rounded-xl font-bold shadow-md hover:shadow-lg transition-all active:scale-[0.98] flex items-center justify-center space-x-2"
                        >
                          <FileText className="w-4 h-4" />
                          <span>상세 분석 보기</span>
                        </button>
                      </motion.div>
                    ))}
                  </motion.div>
                </div>
              </div>
            </motion.div>
          ) : (
            <motion.div
              key="pdf"
              initial={{ opacity: 0, x: 10 }}
              animate={{ opacity: 1, x: 0 }}
              exit={{ opacity: 0, x: 10 }}
              className="absolute inset-0 bg-slate-100 flex flex-col"
              ref={pdfContainerRef}
            >
              <div className="w-full h-full overflow-auto pt-4 pb-32">
                {file ? (
                  <div
                    className={cn(
                      "flex flex-col min-w-full w-fit",
                      pdfScale <= 1 && "items-center",
                    )}
                  >
                    <div className="shadow-2xl bg-white shrink-0 w-fit">
                      <Document
                        file={file}
                        onLoadSuccess={({ numPages }) =>
                          setPdfNumPages(numPages)
                        }
                        loading={
                          <PdfSkeleton width={pdfContainerWidth || 390} />
                        }
                        className={cn(
                          "flex flex-col w-fit",
                          pdfScale <= 1 && "items-center",
                        )}
                      >
                        {Array.from(new Array(pdfNumPages), (_, index) => (
                          <Page
                            key={`page_${index + 1}`}
                            pageNumber={index + 1}
                            width={pdfContainerWidth || 390}
                            scale={pdfScale}
                            loading={
                              <PdfSkeleton
                                width={(pdfContainerWidth || 390) * pdfScale}
                              />
                            }
                            renderTextLayer={false}
                            renderAnnotationLayer={false}
                            className="border-b border-slate-100 last:border-0"
                          />
                        ))}
                      </Document>
                    </div>
                  </div>
                ) : (
                  <div className="flex flex-col items-center justify-center h-full text-slate-400 space-y-4">
                    <FileText className="w-12 h-12 opacity-30" />
                    <p className="font-bold">업로드된 파일이 없습니다.</p>
                  </div>
                )}
              </div>

              {/* PDF Zoom Controls */}
              {file && (
                <div className="absolute bottom-28 right-6 z-50 flex flex-col space-y-2">
                  <button
                    onClick={() =>
                      setPdfScale((prev) => Math.min(prev + 0.2, 2.0))
                    }
                    className="bg-slate-900/90 text-white p-3 rounded-full shadow-lg hover:bg-slate-800"
                  >
                    <Plus className="w-6 h-6" />
                  </button>
                  <button
                    onClick={() =>
                      setPdfScale((prev) => Math.max(prev - 0.2, 0.6))
                    }
                    className="bg-slate-900/90 text-white p-3 rounded-full shadow-lg hover:bg-slate-800"
                  >
                    <Minus className="w-6 h-6" />
                  </button>
                </div>
              )}
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Slide-up Modal (Original Clause Detail) */}
      <AnimatePresence>
        {selectedLegalClause && (
          <>
            <motion.div
              initial={{ opacity: 0 }}
              animate={{ opacity: 0.6 }}
              exit={{ opacity: 0 }}
              onClick={() => setSelectedLegalClause(null)}
              className="absolute inset-0 bg-black z-[210] backdrop-blur-sm"
            />
            <motion.div
              initial={{ y: "100%" }}
              animate={{ y: 0 }}
              exit={{ y: "100%" }}
              transition={{ type: "spring", damping: 25, stiffness: 300 }}
              className="absolute bottom-0 left-0 right-0 bg-slate-100 rounded-t-[32px] z-[220] max-h-[85vh] overflow-hidden flex flex-col shadow-[0_-10px_40px_-5px_rgba(0,0,0,0.2)]"
            >
              <div className="bg-white px-6 pt-6 pb-4 rounded-t-[32px] flex-none relative">
                <div className="absolute top-3 left-1/2 -translate-x-1/2 w-12 h-1.5 bg-slate-200 rounded-full" />
                <button
                  onClick={() => setSelectedLegalClause(null)}
                  className="absolute top-5 right-5 p-2 bg-slate-50 hover:bg-slate-100 rounded-full transition-colors"
                >
                  <Plus className="w-5 h-5 text-slate-400 rotate-45" />
                </button>
                <div className="mt-2">
                  <span className="inline-block bg-red-500 text-white text-[11px] font-bold px-2 py-1 rounded-md mb-2 shadow-sm">
                    위험
                  </span>
                  <h2 className="text-2xl font-black text-slate-900 leading-tight">
                    {selectedLegalClause.title}
                  </h2>
                </div>
              </div>
              <div className="flex-1 overflow-y-auto p-5 space-y-5 bg-slate-100">
                <div className="space-y-2">
                  <div className="flex items-center space-x-2 px-1">
                    <div className="w-1.5 h-1.5 rounded-full bg-slate-400"></div>
                    <span className="text-xs font-bold text-slate-500">
                      내 계약서 조항
                    </span>
                  </div>
                  <div className="bg-white p-5 rounded-2xl shadow-sm border border-slate-200/60 relative overflow-hidden group">
                    <div className="absolute inset-0 bg-gradient-to-br from-white via-white to-orange-50/30 opacity-50"></div>
                    <p className="relative text-[15px] leading-relaxed text-slate-700 font-medium whitespace-pre-wrap">
                      <span className="bg-yellow-200 box-decoration-clone px-1 rounded-sm">
                        {selectedLegalClause.content}
                      </span>
                    </p>
                    <div className="mt-3 flex items-center justify-end">
                      <span className="text-[10px] bg-slate-100 text-slate-500 px-2 py-1 rounded-md font-bold">
                        {selectedLegalClause.law}
                      </span>
                    </div>
                  </div>
                </div>
                <div className="space-y-2">
                  <div className="flex items-center space-x-2 px-1">
                    <div className="w-1.5 h-1.5 rounded-full bg-blue-500"></div>
                    <span className="text-xs font-bold text-blue-600">
                      AI 변호사 조언
                    </span>
                  </div>
                  <div className="bg-white p-5 rounded-2xl shadow-sm border border-blue-100 relative">
                    <div className="flex items-start space-x-4">
                      <div className="flex-none -ml-2 -mt-2">
                        <div className="w-16 h-16 rounded-full bg-blue-50 border-2 border-white shadow-md overflow-hidden relative">
                          <img
                            src="/advisor.png"
                            alt="AI Advisor"
                            className="w-full h-full object-cover transform scale-110 translate-y-1"
                          />
                        </div>
                      </div>
                      <div className="flex-1 relative">
                        <div className="absolute top-4 -left-2 w-3 h-3 bg-blue-50 transform rotate-45 border-l border-b border-blue-100"></div>
                        <div className="bg-blue-50 p-3.5 rounded-xl rounded-tl-none text-sm text-slate-700 leading-relaxed border border-blue-100">
                          <p className="font-bold text-blue-900 mb-1">
                            사장님, 이거 주의하세요!
                          </p>
                          {selectedLegalClause.advice ||
                            "이 조항은 향후 법적 분쟁의 소지가 있습니다. 전문가와 상의하여 내용을 보완하는 것을 추천드립니다."}
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
              </div>
              <div className="bg-white p-5 border-t border-slate-100 pb-10">
                <div className="flex space-x-3">
                  <button className="flex-1 bg-slate-100 hover:bg-slate-200 text-slate-600 py-3.5 rounded-xl font-bold text-sm transition-colors flex items-center justify-center space-x-2">
                    <RefreshCw className="w-4 h-4" />
                    <span>이 조항, 수정될까요?</span>
                  </button>
                  <button className="flex-1 bg-[#3b82f6] hover:bg-blue-600 text-white py-3.5 rounded-xl font-bold text-sm transition-colors flex items-center justify-center space-x-2 shadow-lg shadow-blue-200">
                    <MessageCircle className="w-4 h-4" />
                    <span>변호사에게 물어보기</span>
                  </button>
                </div>
              </div>
            </motion.div>
          </>
        )}
      </AnimatePresence>

      {/* Persistent Floating Download Button */}
      <div className="absolute bottom-0 left-0 right-0 p-6 bg-gradient-to-t from-slate-50 via-slate-50 to-transparent pointer-events-none">
        <button
          onClick={downloadPDF}
          disabled={isDownloading}
          className={cn(
            "w-full bg-[#1e293b] text-white h-16 rounded-full font-black shadow-2xl flex items-center justify-center space-x-3 hover:bg-slate-800 transition-all active:scale-[0.98] pointer-events-auto ring-4 ring-white/30",
            isDownloading && "opacity-75 cursor-not-allowed",
          )}
        >
          {isDownloading ? (
            <div className="w-5 h-5 border-2 border-white/30 border-t-white rounded-full animate-spin" />
          ) : (
            <Download className="w-5 h-5" />
          )}
          <span>
            {isDownloading ? "보고서 생성 중..." : "보고서 PDF 다운로드"}
          </span>
        </button>
      </div>
    </div>
  );
};

export default Result;
