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
} from "lucide-react";
import { cn } from "../lib/utils";
import { useStore } from "../store/useStore";
import { downloadHighlightedReport, downloadReport } from "../api/contracts";
import { useContractQueries } from "../hooks/useContractQueries";
import { useApiError } from "../hooks/useApiError";
import type { AnalysisResultItem } from "../types/api";
import { Document, Page, pdfjs } from "react-pdf";
import { motion, AnimatePresence } from "framer-motion";
import RiskDetailDrawer from "../components/RiskDetailDrawer";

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

const containerVariants = {
  hidden: { opacity: 0 },
  visible: {
    opacity: 1,
    transition: {
      delayChildren: 1.2,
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

  const { analysisQuery, highlightQuery } = useContractQueries(
    contractId,
    accessToken,
  );
  const { handleError } = useApiError();
  const analysisResult = analysisQuery.data;
  const highlightedFile = highlightQuery.data;
  const isFetchingHighlight = highlightQuery.isLoading;

  const resultRef = useRef<HTMLDivElement>(null);
  const pdfContainerRef = useRef<HTMLDivElement>(null);
  const [activeTab, setActiveTab] = useState<"report" | "pdf">("report");
  const [isDownloading, setIsDownloading] = useState(false);
  const [isDownloadingHighlight, setIsDownloadingHighlight] = useState(false);
  const [isTypingComplete, setIsTypingComplete] = useState(hasTypedSummary);

  // No typing animation - just show bubbles when data is ready
  useEffect(() => {
    if (analysisResult?.status === "COMPLETED" && !hasTypedSummary) {
      const timer = setTimeout(() => {
        setIsTypingComplete(true);
        setHasTypedSummary(true);
      }, 600); // Longer delay for page transition to complete
      return () => clearTimeout(timer);
    }
  }, [analysisResult, hasTypedSummary, setHasTypedSummary]);

  // PDF State
  const [pdfNumPages, setPdfNumPages] = useState<number>(0);
  const [pdfContainerWidth, setPdfContainerWidth] = useState<number>(0);
  const [pdfScale, setPdfScale] = useState(1.0);

  // Modal State
  const [selectedLegalClause, setSelectedLegalClause] = useState<{
    id: string;
    title: string;
    content: string;
    law: string;
    advice: string;
    negotiationScript: string;
  } | null>(null);

  useEffect(() => {
    if (pdfContainerRef.current) {
      setPdfContainerWidth(pdfContainerRef.current.clientWidth);
    }
  }, [activeTab]);

  useEffect(() => {
    if (activeTab === "report" && analysisResult?.status === "COMPLETED") {
      setIsTypingComplete(true);
      setHasTypedSummary(true);
    }
  }, [activeTab, analysisResult, setHasTypedSummary]);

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
      handleError(error);
    } finally {
      setIsDownloading(false);
    }
  };

  const downloadHighlightedPDF = async () => {
    if (!contractId || !accessToken || isDownloadingHighlight) return;
    setIsDownloadingHighlight(true);

    try {
      const blob = await downloadHighlightedReport(contractId, accessToken);
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = `highlighted_contract_${new Date().toLocaleDateString()}.pdf`;
      document.body.appendChild(a);
      a.click();
      window.URL.revokeObjectURL(url);
      document.body.removeChild(a);
    } catch (error) {
      console.error("Highlighted PDF download failed:", error);
      handleError(error);
    } finally {
      setIsDownloadingHighlight(false);
    }
  };

  const handleShowOriginal = (cid: string) => {
    const resultItem = (analysisResult?.results || []).find(
      (r: AnalysisResultItem) => r.cid === cid,
    );
    if (resultItem) {
      setSelectedLegalClause({
        id: resultItem.cid,
        title: resultItem.tagName,
        content: resultItem.text,
        law: resultItem.checkItem,
        advice: resultItem.aiAnalysis,
        negotiationScript: resultItem.negotiationScript,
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
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.2 }}
              className="flex flex-col h-full overflow-hidden"
              ref={resultRef}
            >
              {/* Banner matching the image - Fixed at top of tab */}
              <div className="bg-white border-b border-slate-200 flex-none z-30 shadow-sm shadow-slate-100/50">
                <div className="px-5 py-3.5 flex items-center justify-between relative bg-white">
                  <div className="flex items-center space-x-3">
                    <div className="relative">
                      <div className="relative bg-red-50 p-2 rounded-full border border-red-100 z-10">
                        <AlertTriangle className="w-5 h-5 text-red-500" />
                      </div>
                      {/* Seamless Soft Pulse Echo - Limited to 6 cycles */}
                      <motion.div
                        animate={{
                          scale: [1, 2],
                          opacity: [0, 0.2, 0],
                        }}
                        transition={{
                          duration: 4,
                          repeat: 5, // Total 6 times then stops
                          ease: "easeInOut",
                        }}
                        className="absolute inset-0 bg-red-400 rounded-full z-0"
                      />
                    </div>
                    <div>
                      <h3 className="text-[15px] font-bold text-slate-800">
                        위험 조항{" "}
                        <span className="text-red-500">
                          {analysisQuery.isLoading ||
                          analysisResult?.status === "ANALYZING" ? (
                            <span className="inline-block w-8 h-5 bg-slate-100 animate-pulse rounded align-middle mx-1" />
                          ) : (
                            `${analysisResult?.results.length || 0}건`
                          )}
                        </span>
                        이 감지되었습니다
                      </h3>
                      <p className="text-xs text-slate-400 font-medium">
                        {analysisResult?.status === "COMPLETED"
                          ? "전체 분석 완료"
                          : "AI가 분석하고 있어요..."}
                      </p>
                    </div>
                  </div>
                </div>
              </div>

              {/* Scrollable Content Area */}
              <div className="flex-1 overflow-y-auto pb-32">
                <div className="px-5 pt-6 space-y-6">
                  {/* Summary Bubbles - Staggered appearance */}
                  {analysisQuery.isLoading ||
                  analysisResult?.status === "ANALYZING" ? (
                    <div className="bg-white p-5 rounded-[24px] rounded-tl-none border border-slate-200/60 shadow-sm relative">
                      <span className="flex items-center space-x-2 text-slate-400">
                        <RefreshCw className="w-4 h-4 animate-spin" />
                        <span>분석 결과를 생성하고 있습니다...</span>
                      </span>
                      {/* SVG Tail */}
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
                  ) : (
                    <div className="space-y-3">
                      {/* First Bubble: Greeting */}
                      <motion.div
                        initial={
                          hasTypedSummary
                            ? { opacity: 1, y: 0 }
                            : { opacity: 0, y: 10 }
                        }
                        animate={
                          isTypingComplete
                            ? { opacity: 1, y: 0 }
                            : { opacity: 0, y: 10 }
                        }
                        transition={{
                          duration: 0.5,
                          ease: "easeOut",
                          delay: 0.4,
                        }}
                        className="bg-white p-5 rounded-[24px] rounded-tl-none border border-slate-200/60 shadow-sm relative"
                      >
                        <p className="text-[15px] text-slate-700 leading-relaxed font-medium">
                          {analysisResult?.reportInfo
                            ? `안녕하세요! ${analysisResult.reportInfo.brandName} 계약서 분석을 완료했습니다.`
                            : "계약서 분석이 완료되었습니다."}
                        </p>
                        {/* SVG Tail */}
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
                      </motion.div>

                      {/* Second Bubble: Risk Summary */}
                      <motion.div
                        initial={
                          hasTypedSummary
                            ? { opacity: 1, y: 0 }
                            : { opacity: 0, y: 10 }
                        }
                        animate={
                          isTypingComplete
                            ? { opacity: 1, y: 0 }
                            : { opacity: 0, y: 10 }
                        }
                        transition={{
                          duration: 0.5,
                          ease: "easeOut",
                          delay: 0.8,
                        }}
                        className="bg-white p-5 rounded-[24px] rounded-tl-none border border-slate-200/60 shadow-sm relative"
                      >
                        <p className="text-[15px] text-slate-700 leading-relaxed font-medium">
                          중요한 위험 조항{" "}
                          <span className="font-bold text-red-600">
                            {analysisResult?.results?.length || 0}건
                          </span>
                          이 발견되었습니다. 아래 내용을 확인해 보세요.
                        </p>
                        {/* SVG Tail */}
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
                      </motion.div>
                    </div>
                  )}

                  {/* Risk Cards with staggered animation - Triggered after typing */}
                  <motion.div
                    variants={containerVariants}
                    initial={hasTypedSummary ? "visible" : "hidden"}
                    animate={
                      isTypingComplete && analysisResult?.status === "COMPLETED"
                        ? "visible"
                        : "hidden"
                    }
                    className="space-y-6"
                  >
                    {(analysisResult?.results || []).map(
                      (risk: AnalysisResultItem) => (
                        <motion.div
                          key={risk.cid}
                          variants={itemVariants}
                          className="bg-white border-[4px] border-amber-300 rounded-[28px] p-5 shadow-lg shadow-amber-100/50 space-y-4"
                        >
                          <div className="flex items-center space-x-2 text-amber-600 font-black tracking-tight cursor-default">
                            <AlertTriangle className="w-6 h-6 fill-amber-100" />
                            <span className="text-lg">
                              {risk.tagName}{" "}
                              <span className="text-gray">감지됨</span>
                            </span>
                            <ChevronRight className="w-5 h-5 ml-auto text-amber-400" />
                          </div>

                          <div className="bg-slate-50 border border-slate-100 p-4 rounded-xl">
                            <p className="text-[14px] text-slate-700 leading-relaxed font-medium">
                              {risk.text}
                            </p>
                          </div>

                          <button
                            onClick={() => handleShowOriginal(risk.cid)}
                            className="w-full bg-gradient-to-r from-[#3b82f6] to-[#2563eb] text-white py-3.5 rounded-xl font-bold shadow-md hover:shadow-lg transition-all active:scale-[0.98] flex items-center justify-center space-x-2"
                          >
                            <FileText className="w-4 h-4" />
                            <span>상세 분석 보기</span>
                          </button>
                        </motion.div>
                      ),
                    )}
                  </motion.div>
                </div>
              </div>
            </motion.div>
          ) : (
            <motion.div
              key="pdf"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.2 }}
              className="absolute inset-0 bg-slate-100 flex flex-col"
              ref={pdfContainerRef}
            >
              {/* Highlight Download Header */}
              <div className="px-6 py-4 bg-white border-b border-slate-100 flex items-center justify-between flex-none sticky top-0 z-10 shadow-sm">
                <div className="flex items-center space-x-2">
                  <FileText className="w-5 h-5 text-blue-600" />
                  <span className="text-sm font-bold text-slate-700">
                    주의해서 보실 곳을 표시했어요.
                  </span>
                </div>
                <button
                  onClick={downloadHighlightedPDF}
                  disabled={!highlightedFile || isDownloadingHighlight}
                  className="bg-blue-600 hover:bg-blue-700 text-white px-4 py-2 rounded-xl text-xs font-bold flex items-center space-x-2 transition-all active:scale-[0.98] disabled:opacity-50 shadow-md shadow-blue-100"
                >
                  {isDownloadingHighlight ? (
                    <RefreshCw className="w-3.5 h-3.5 animate-spin" />
                  ) : (
                    <Download className="w-3.5 h-3.5" />
                  )}
                  <span>PDF 다운로드</span>
                </button>
              </div>
              <div className="w-full h-full overflow-auto pt-4 pb-32">
                {isFetchingHighlight ? (
                  <div
                    className={cn(
                      "flex flex-col min-w-full w-fit items-center",
                    )}
                  >
                    <PdfSkeleton width={pdfContainerWidth || 390} />
                  </div>
                ) : highlightedFile || file ? (
                  <div
                    className={cn(
                      "flex flex-col min-w-full w-fit",
                      pdfScale <= 1 && "items-center",
                    )}
                  >
                    <div className="shadow-2xl bg-white shrink-0 w-fit">
                      <Document
                        file={highlightedFile || file}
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
      {/* Slide-up Modal (Original Clause Detail) */}
      <RiskDetailDrawer
        isOpen={!!selectedLegalClause}
        onClose={() => setSelectedLegalClause(null)}
        data={selectedLegalClause}
      />

      {/* Persistent Floating Download Button */}
      <div className="absolute bottom-0 left-0 right-0 px-6 pt-4 pb-4 bg-gradient-to-t from-slate-50 via-slate-50 to-transparent pointer-events-none">
        <button
          onClick={downloadPDF}
          disabled={isDownloading}
          className={cn(
            "w-full bg-[#1e293b] text-white h-14 rounded-full font-black shadow-2xl flex items-center justify-center space-x-3 hover:bg-slate-800 transition-all active:scale-[0.98] pointer-events-auto ring-4 ring-white/30",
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
